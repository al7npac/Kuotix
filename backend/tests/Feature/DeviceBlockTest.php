<?php

use App\Models\Device;
use App\Models\User;

it('rejects blocked device with device_blocked code', function () {
    $user = User::factory()->create(['role' => 'user']);
    $device = Device::create([
        'user_id' => $user->id,
        'device_uuid' => 'dddddddd-dddd-dddd-dddd-dddddddddddd',
        'status' => Device::STATUS_BLOCKED,
        'blocked_at' => now(),
        'blocked_reason' => 'Manual block',
        'first_seen_at' => now(),
        'last_seen_at' => now(),
    ]);

    $token = $user->createToken('test');
    $token->accessToken->forceFill(['device_id' => $device->id])->save();

    $this->withToken($token->plainTextToken)
        ->getJson('/api/rates')
        ->assertStatus(403)
        ->assertJsonPath('code', 'device_blocked');
});

it('blocks a device and revokes its tokens', function () {
    $owner = User::factory()->create(['role' => 'owner']);
    $ownerDevice = Device::create([
        'user_id' => $owner->id,
        'device_uuid' => 'eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee',
        'status' => Device::STATUS_ACTIVE,
        'first_seen_at' => now(),
        'last_seen_at' => now(),
    ]);
    $ownerToken = $owner->createToken('owner');
    $ownerToken->accessToken->forceFill(['device_id' => $ownerDevice->id])->save();

    $user = User::factory()->create();
    $targetDevice = Device::create([
        'user_id' => $user->id,
        'device_uuid' => 'ffffffff-ffff-ffff-ffff-ffffffffffff',
        'status' => Device::STATUS_ACTIVE,
        'first_seen_at' => now(),
        'last_seen_at' => now(),
    ]);
    $targetToken = $user->createToken('target');
    $targetToken->accessToken->forceFill(['device_id' => $targetDevice->id])->save();

    $this->withToken($ownerToken->plainTextToken)
        ->postJson('/api/admin/devices/'.$targetDevice->device_uuid.'/block', ['reason' => 'Stolen'])
        ->assertOk()
        ->assertJsonPath('device.status', Device::STATUS_BLOCKED);

    $this->assertDatabaseHas('devices', ['id' => $targetDevice->id, 'status' => Device::STATUS_BLOCKED]);
    $this->assertDatabaseCount('personal_access_tokens', 1); // only owner token remains

    $this->withToken($targetToken->plainTextToken)
        ->withHeader('X-Device-Uuid', $targetDevice->device_uuid)
        ->getJson('/api/rates')
        ->assertStatus(403)
        ->assertJsonPath('code', 'device_blocked');
});
