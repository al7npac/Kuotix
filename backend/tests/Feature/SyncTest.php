<?php

use App\Models\Device;
use App\Models\Transaction;
use App\Models\User;
use Illuminate\Support\Str;

function authUserWithDevice(): array
{
    $user = User::factory()->create(['role' => 'user']);
    $device = Device::create([
        'user_id' => $user->id,
        'device_uuid' => (string) Str::uuid(),
        'status' => Device::STATUS_ACTIVE,
        'first_seen_at' => now(),
        'last_seen_at' => now(),
    ]);
    $token = $user->createToken('test');
    $token->accessToken->forceFill(['device_id' => $device->id])->save();

    return [$user, $token->plainTextToken];
}

it('pushes and pulls categories and transactions', function () {
    [$user, $token] = authUserWithDevice();
    $catUuid = (string) Str::uuid();
    $txUuid = (string) Str::uuid();
    $now = now()->toISOString();

    $push = $this->withToken($token)->postJson('/api/sync/push', [
        'categories' => [
            ['uuid' => $catUuid, 'name' => 'Comida', 'kind' => 'expense', 'updated_at' => $now, 'deleted_at' => null],
        ],
        'transactions' => [
            [
                'uuid' => $txUuid,
                'type' => 'expense',
                'amount' => 12.50,
                'currency' => 'USD',
                'rate_used' => 1.0,
                'category_uuid' => $catUuid,
                'note' => 'Lunch',
                'occurred_at' => $now,
                'updated_at' => $now,
                'deleted_at' => null,
            ],
        ],
    ]);

    $push->assertOk()->assertJsonPath('ok', true);

    $this->assertDatabaseHas('categories', ['uuid' => $catUuid, 'user_id' => $user->id, 'name' => 'Comida']);
    $this->assertDatabaseHas('transactions', ['uuid' => $txUuid, 'user_id' => $user->id, 'category_uuid' => $catUuid]);

    $pull = $this->withToken($token)->getJson('/api/sync/pull');
    $pull->assertOk()
        ->assertJsonCount(1, 'categories')
        ->assertJsonCount(1, 'transactions')
        ->assertJsonPath('transactions.0.uuid', $txUuid);
});

it('resolves conflicts by latest updated_at', function () {
    [$user, $token] = authUserWithDevice();
    $txUuid = (string) Str::uuid();

    $older = now()->subMinutes(5)->toISOString();
    $newer = now()->toISOString();

    $this->withToken($token)->postJson('/api/sync/push', [
        'transactions' => [[
            'uuid' => $txUuid,
            'type' => 'expense',
            'amount' => 10.00,
            'currency' => 'USD',
            'rate_used' => 1.0,
            'category_uuid' => null,
            'note' => 'Newer',
            'occurred_at' => $newer,
            'updated_at' => $newer,
            'deleted_at' => null,
        ]],
    ])->assertOk();

    // Older update should be ignored
    $this->withToken($token)->postJson('/api/sync/push', [
        'transactions' => [[
            'uuid' => $txUuid,
            'type' => 'expense',
            'amount' => 5.00,
            'currency' => 'USD',
            'rate_used' => 1.0,
            'category_uuid' => null,
            'note' => 'Older',
            'occurred_at' => $older,
            'updated_at' => $older,
            'deleted_at' => null,
        ]],
    ])->assertOk();

    $tx = Transaction::where('uuid', $txUuid)->firstOrFail();
    expect($tx->note)->toBe('Newer');
    expect((float) $tx->amount)->toBe(10.0);
});

it('propagates soft deletes via sync', function () {
    [$user, $token] = authUserWithDevice();
    $txUuid = (string) Str::uuid();
    $t1 = now()->subMinute()->toISOString();
    $t2 = now()->toISOString();

    $this->withToken($token)->postJson('/api/sync/push', [
        'transactions' => [[
            'uuid' => $txUuid, 'type' => 'income', 'amount' => 20, 'currency' => 'USD', 'rate_used' => 1,
            'category_uuid' => null, 'note' => null, 'occurred_at' => $t1, 'updated_at' => $t1, 'deleted_at' => null,
        ]],
    ])->assertOk();

    $this->withToken($token)->postJson('/api/sync/push', [
        'transactions' => [[
            'uuid' => $txUuid, 'type' => 'income', 'amount' => 20, 'currency' => 'USD', 'rate_used' => 1,
            'category_uuid' => null, 'note' => null, 'occurred_at' => $t1, 'updated_at' => $t2, 'deleted_at' => $t2,
        ]],
    ])->assertOk();

    $this->assertSoftDeleted('transactions', ['uuid' => $txUuid]);

    $pull = $this->withToken($token)->getJson('/api/sync/pull');
    $pull->assertOk();
    expect($pull->json('transactions.0.deleted_at'))->not->toBeNull();
});
