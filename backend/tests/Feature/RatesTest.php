<?php

use App\Models\Device;
use App\Models\ExchangeRate;
use App\Models\User;
use Illuminate\Support\Facades\Http;

function authToken(): string
{
    $user = User::factory()->create(['role' => 'user']);
    $device = Device::create([
        'user_id' => $user->id,
        'device_uuid' => '12121212-1212-1212-1212-121212121212',
        'status' => Device::STATUS_ACTIVE,
        'first_seen_at' => now(),
        'last_seen_at' => now(),
    ]);
    $token = $user->createToken('test');
    $token->accessToken->forceFill(['device_id' => $device->id])->save();

    return $token->plainTextToken;
}

it('returns latest stored rates', function () {
    $token = authToken();

    ExchangeRate::create([
        'currency' => 'USD',
        'source' => 'oficial',
        'name' => 'Dólar',
        'buy' => null,
        'sell' => null,
        'average' => 900.00000000,
        'source_updated_at' => now()->subDay(),
        'fetched_at' => now()->subDay(),
    ]);
    ExchangeRate::create([
        'currency' => 'USD',
        'source' => 'oficial',
        'name' => 'Dólar',
        'buy' => null,
        'sell' => null,
        'average' => 939.32330000,
        'source_updated_at' => '2026-12-11T00:00:00-04:00',
        'fetched_at' => now(),
    ]);
    ExchangeRate::create([
        'currency' => 'EUR',
        'source' => 'oficial',
        'name' => 'Euro',
        'buy' => null,
        'sell' => null,
        'average' => 1014.03707528,
        'source_updated_at' => '2026-12-11T00:00:00-04:00',
        'fetched_at' => now(),
    ]);

    $response = $this->withToken($token)->getJson('/api/rates');

    $response->assertOk()
        ->assertJsonCount(2, 'rates')
        ->assertJsonFragment(['currency' => 'USD', 'source' => 'oficial', 'average' => 939.3233])
        ->assertJsonFragment(['currency' => 'EUR', 'source' => 'oficial']);
});

it('fetches and stores rates from provider', function () {
    Http::fake([
        've.dolarapi.com/*' => Http::response([
            [
                'moneda' => 'USD',
                'fuente' => 'oficial',
                'nombre' => 'Dólar',
                'compra' => null,
                'venta' => null,
                'promedio' => 939.3233,
                'fechaActualizacion' => '2026-12-11T00:00:00-04:00',
            ],
            [
                'moneda' => 'EUR',
                'fuente' => 'oficial',
                'nombre' => 'Euro',
                'compra' => null,
                'venta' => null,
                'promedio' => 1014.03707528,
                'fechaActualizacion' => '2026-12-11T00:00:00-04:00',
            ],
        ], 200),
    ]);

    $this->artisan('rates:fetch')->assertExitCode(0);

    $this->assertDatabaseHas('exchange_rates', ['currency' => 'USD', 'source' => 'oficial']);
    $this->assertDatabaseHas('exchange_rates', ['currency' => 'EUR', 'source' => 'oficial']);
    expect(ExchangeRate::count())->toBe(2);
});

it('keeps last stored rates when provider fails', function () {
    ExchangeRate::create([
        'currency' => 'USD',
        'source' => 'oficial',
        'name' => 'Dólar',
        'buy' => null,
        'sell' => null,
        'average' => 939.32330000,
        'source_updated_at' => '2026-12-11T00:00:00-04:00',
        'fetched_at' => now(),
    ]);

    Http::fake([
        've.dolarapi.com/*' => Http::response('error', 500),
    ]);

    $this->artisan('rates:fetch')->assertExitCode(0);

    expect(ExchangeRate::count())->toBe(1);
    expect((float) ExchangeRate::first()->average)->toBe(939.3233);
});
