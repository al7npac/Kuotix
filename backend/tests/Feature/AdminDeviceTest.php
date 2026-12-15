<?php

use App\Models\Device;
use App\Models\User;

function tokenForDevice(User $user, Device $device): string
{
    $token = $user->createToken('test');
    $token->accessToken->forceFill(['device_id' => $device->id])->save();
    $device->forceFill(['last_seen_at' => now()])->save();

    return $token->plainTextToken;
}

it('returns 403 for user on admin routes', function () {
    $user = User::factory()->create(['role' => 'user']);
    $device = Device::create([
        'user_id' => $user->id,
        'device_uuid' => 'aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa',
        'status' => Device::STATUS_ACTIVE,
        'first_seen_at' => now(),
        'last_seen_at' => now(),
    ]);
    $token = tokenForDevice($user, $device);

    $this->withToken($token)->getJson('/api/admin/users')->assertStatus(403)->assertJsonPath('code', 'forbidden');
    $this->withToken($token)->getJson('/api/admin/users/'.$user->id.'/devices')->assertStatus(403)->assertJsonPath('code', 'forbidden');
    $this->withToken($token)->getJson('/api/admin/devices')->assertStatus(403)->assertJsonPath('code', 'forbidden');
    $this->withToken($token)->getJson('/api/admin/stats')->assertStatus(403)->assertJsonPath('code', 'forbidden');
    $this->withToken($token)->postJson('/api/admin/devices/'.$device->device_uuid.'/approve')->assertStatus(403)->assertJsonPath('code', 'forbidden');
    $this->withToken($token)->postJson('/api/admin/devices/'.$device->device_uuid.'/block')->assertStatus(403)->assertJsonPath('code', 'forbidden');
    $this->withToken($token)->postJson('/api/admin/devices/'.$device->device_uuid.'/unblock')->assertStatus(403)->assertJsonPath('code', 'forbidden');
});

it('allows owner to list stats and manage devices', function () {
    $owner = User::factory()->create(['role' => 'owner']);
    $ownerDevice = Device::create([
        'user_id' => $owner->id,
        'device_uuid' => 'bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb',
        'status' => Device::STATUS_ACTIVE,
        'first_seen_at' => now(),
        'last_seen_at' => now(),
    ]);
    $ownerToken = tokenForDevice($owner, $ownerDevice);

    $otherUser = User::factory()->create(['role' => 'user']);
    $pending = Device::create([
        'user_id' => $otherUser->id,
        'device_uuid' => 'cccccccc-cccc-cccc-cccc-cccccccccccc',
        'status' => Device::STATUS_PENDING,
        'first_seen_at' => now(),
        'last_seen_at' => now(),
    ]);

    $this->withToken($ownerToken)->getJson('/api/admin/stats')
        ->assertOk()
        ->assertJsonPath('total', 2)
        ->assertJsonPath('pending', 1)
        ->assertJsonPath('active', 1);

    $this->withToken($ownerToken)->postJson('/api/admin/devices/'.$pending->device_uuid.'/approve')
        ->assertOk()
        ->assertJsonPath('device.status', Device::STATUS_ACTIVE);

    $this->withToken($ownerToken)->postJson('/api/admin/devices/'.$pending->device_uuid.'/block', ['reason' => 'Lost'])
        ->assertOk()
        ->assertJsonPath('device.status', Device::STATUS_BLOCKED)
        ->assertJsonPath('device.blocked_reason', 'Lost');

    $this->assertDatabaseMissing('personal_access_tokens', ['device_id' => $pending->id]);
});
