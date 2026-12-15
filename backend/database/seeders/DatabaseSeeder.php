<?php

namespace Database\Seeders;

use App\Models\AppConfig;
use App\Models\Device;
use App\Models\User;
use Illuminate\Database\Seeder;
use Illuminate\Support\Facades\Hash;

class DatabaseSeeder extends Seeder
{
    public function run(): void
    {
        $owner = User::query()->updateOrCreate(
            ['email' => env('OWNER_SEED_EMAIL', 'owner@kuotix.local')],
            [
                'name' => 'Owner Kuotix',
                'password' => Hash::make(env('OWNER_SEED_PASSWORD', 'Password123!')),
                'role' => 'owner',
            ]
        );

        User::query()->updateOrCreate(
            ['email' => env('USER_SEED_EMAIL', 'user@kuotix.local')],
            [
                'name' => 'User Kuotix',
                'password' => Hash::make(env('USER_SEED_PASSWORD', 'Password123!')),
                'role' => 'user',
            ]
        );

        Device::query()->updateOrCreate(
            [
                'user_id' => $owner->id,
                'device_uuid' => '00000000-0000-0000-0000-000000000001',
            ],
            [
                'name' => 'Owner Seed Device',
                'model' => 'Seed Phone',
                'android_version' => '14',
                'app_version' => '1.0.0',
                'status' => Device::STATUS_ACTIVE,
                'first_seen_at' => now(),
                'last_seen_at' => now(),
            ]
        );

        $extraOwnerDeviceUuid = env('OWNER_SEED_DEVICE_UUID');
        if (is_string($extraOwnerDeviceUuid) && $extraOwnerDeviceUuid !== '') {
            Device::query()->updateOrCreate(
                [
                    'user_id' => $owner->id,
                    'device_uuid' => $extraOwnerDeviceUuid,
                ],
                [
                    'name' => env('OWNER_SEED_DEVICE_NAME', 'Owner Test Device'),
                    'model' => env('OWNER_SEED_DEVICE_MODEL', 'Test Device'),
                    'android_version' => env('OWNER_SEED_DEVICE_ANDROID', '16'),
                    'app_version' => '1.0.0',
                    'status' => Device::STATUS_ACTIVE,
                    'first_seen_at' => now(),
                    'last_seen_at' => now(),
                    'blocked_at' => null,
                    'blocked_reason' => null,
                ]
            );
        }

        AppConfig::query()->firstOrCreate([], [
            'latest_version_name' => '1.0.0',
            'latest_version_code' => 10000,
            'min_version_code' => 10000,
            'release_url' => null,
            'apk_url' => null,
            'apk_sha256' => null,
            'notes' => 'Initial local version.',
        ]);
    }
}
