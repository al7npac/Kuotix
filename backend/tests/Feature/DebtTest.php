<?php

use App\Models\DebtInstallment;
use App\Models\Device;
use App\Models\ExchangeRate;
use App\Models\User;
use Illuminate\Support\Str;

function debtAuth(): array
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

it('creates a debt with the mandatory schedule example', function () {
    [$user, $token] = debtAuth();

    $res = $this->withToken($token)->postJson('/api/debts', [
        'direction' => 'owed_by_me',
        'person_name' => 'Banco Demo',
        'principal_amount' => 2200,
        'currency' => 'USD',
        'interest_rate_percent' => 18,
        'rate_base' => 'annual',
        'interest_type' => 'fixed_balance',
        'installments_count' => 12,
        'periodicity' => 'monthly',
        'start_date' => '2026-01-01',
        'late_fee_percent' => 5,
    ]);

    $res->assertCreated();
    $res->assertJsonPath('debt.installment_amount', '201.69');
    $res->assertJsonPath('debt.total_payable', '2420.28');
    $res->assertJsonPath('debt.total_interest', '220.28');
    expect($res->json('debt.installments'))->toHaveCount(12);
});

it('registers a cross-currency payment using cached exchange rate', function () {
    [$user, $token] = debtAuth();

    ExchangeRate::create([
        'currency' => 'USD',
        'source' => 'oficial',
        'name' => 'Dólar',
        'buy' => null,
        'sell' => null,
        'average' => 100.00000000,
        'source_updated_at' => now(),
        'fetched_at' => now(),
    ]);

    $create = $this->withToken($token)->postJson('/api/debts', [
        'direction' => 'owed_to_me',
        'person_name' => 'Cliente',
        'principal_amount' => 100,
        'currency' => 'USD',
        'interest_rate_percent' => 0,
        'rate_base' => 'annual',
        'interest_type' => 'none',
        'installments_count' => 1,
        'periodicity' => 'monthly',
        'start_date' => now()->toDateString(),
        'late_fee_percent' => 0,
    ])->assertCreated();

    $debtUuid = $create->json('debt.uuid');
    $instUuid = $create->json('debt.installments.0.uuid');

    $pay = $this->withToken($token)->postJson("/api/debts/{$debtUuid}/installments/{$instUuid}/pay", [
        'amount' => 10000,
        'currency' => 'VES',
        'rate_used' => 0.01, // 1 VES = 0.01 USD (explicit)
    ]);

    $pay->assertOk();
    $pay->assertJsonPath('debt.installments.0.status', 'paid');
    $this->assertDatabaseHas('debt_payments', [
        'installment_uuid' => $instUuid,
        'currency' => 'VES',
        'amount' => 10000.00,
    ]);
});

it('marks overdue installments late and applies late fee once', function () {
    [$user, $token] = debtAuth();

    $create = $this->withToken($token)->postJson('/api/debts', [
        'direction' => 'owed_by_me',
        'person_name' => 'Persona',
        'principal_amount' => 1000,
        'currency' => 'USD',
        'interest_rate_percent' => 0,
        'rate_base' => 'annual',
        'interest_type' => 'none',
        'installments_count' => 2,
        'periodicity' => 'monthly',
        'start_date' => now()->subMonths(2)->toDateString(),
        'late_fee_percent' => 10,
    ])->assertCreated();

    $uuid = $create->json('debt.uuid');
    $firstUuid = $create->json('debt.installments.0.uuid');

    $this->withToken($token)->getJson('/api/debts/'.$uuid)->assertOk();
    $inst = DebtInstallment::where('uuid', $firstUuid)->firstOrFail();
    expect($inst->status)->toBe('late');
    expect((string) $inst->late_fee_amount)->toBe('50.00');
    expect((string) $inst->amount)->toBe('550.00');

    // calling again should not apply twice
    $this->withToken($token)->getJson('/api/debts/'.$uuid)->assertOk();
    $inst->refresh();
    expect((string) $inst->late_fee_amount)->toBe('50.00');
    expect((string) $inst->amount)->toBe('550.00');
});
