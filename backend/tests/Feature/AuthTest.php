<?php

use App\Models\Device;
use App\Models\User;

it('registers a user and creates a pending device token context', function () {
    $response = $this->postJson('/api/auth/register', [
        'name' => 'Test User',
        'email' => 'test@example.com',
        'password' => 'Password123!',
        'password_confirmation' => 'Password123!',
        'device_uuid' => '11111111-1111-1111-1111-111111111111',
        'device_name' => 'Pixel Test',
        'app_version' => '1.0.0',
    ]);

    $response->assertStatus(403)
        ->assertJsonPath('code', 'device_pending');

    $this->assertDatabaseHas('users', ['email' => 'test@example.com', 'role' => 'user']);
    $this->assertDatabaseHas('devices', [
        'device_uuid' => '11111111-1111-1111-1111-111111111111',
        'status' => Device::STATUS_PENDING,
    ]);
});

it('registers first owner device as active and returns token', function () {
    $owner = User::factory()->create(['role' => 'owner', 'email' => 'owner2@example.com']);

    $response = $this->postJson('/api/auth/login', [
        'email' => $owner->email,
        'password' => 'password',
        'device_uuid' => '22222222-2222-2222-2222-222222222222',
        'device_name' => 'Owner Phone',
    ]);

    $response->assertOk()
        ->assertJsonPath('user.role', 'owner')
        ->assertJsonPath('device.status', Device::STATUS_ACTIVE)
        ->assertJsonStructure(['token', 'user' => ['id', 'email', 'role'], 'device' => ['id', 'status']]);
});

it('logs in active device and logs out revoking token', function () {
    $user = User::factory()->create(['role' => 'user']);
    $device = Device::create([
        'user_id' => $user->id,
        'device_uuid' => '33333333-3333-3333-3333-333333333333',
        'name' => 'Phone',
        'status' => Device::STATUS_ACTIVE,
        'first_seen_at' => now(),
        'last_seen_at' => now(),
    ]);

    $login = $this->postJson('/api/auth/login', [
        'email' => $user->email,
        'password' => 'password',
        'device_uuid' => $device->device_uuid,
    ]);

    $login->assertOk();
    $token = $login->json('token');

    $logout = $this->withHeader('Authorization', 'Bearer '.$token)
        ->postJson('/api/auth/logout');

    $logout->assertOk()->assertJsonPath('message', 'Logged out.');
    $this->assertDatabaseCount('personal_access_tokens', 0);
});

it('logs in with mixed-case email', function () {
    $user = User::factory()->create(['role' => 'user', 'email' => 'case@example.com']);
    $device = Device::create([
        'user_id' => $user->id,
        'device_uuid' => '55555555-5555-5555-5555-555555555555',
        'status' => Device::STATUS_ACTIVE,
        'first_seen_at' => now(),
        'last_seen_at' => now(),
    ]);

    $this->postJson('/api/auth/login', [
        'email' => 'CASE@EXAMPLE.COM',
        'password' => 'password',
        'device_uuid' => $device->device_uuid,
    ])->assertOk()->assertJsonPath('user.email', 'case@example.com');
});
