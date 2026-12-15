<?php

namespace App\Http\Controllers\Api\Admin;

use App\Http\Controllers\Controller;
use App\Models\Device;
use App\Models\User;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;
use Laravel\Sanctum\PersonalAccessToken;

class DeviceAdminController extends Controller
{
    public function users(): JsonResponse
    {
        $users = User::query()->orderBy('id')->get(['id', 'name', 'email', 'role']);

        return response()->json(['users' => $users]);
    }

    public function devicesByUser(User $user): JsonResponse
    {
        $devices = Device::with('user:id,name,email,role')
            ->where('user_id', $user->id)
            ->orderByDesc('last_seen_at')
            ->orderByDesc('id')
            ->get()
            ->map(fn (Device $d) => $this->payload($d));

        return response()->json(['devices' => $devices]);
    }

    public function index(Request $request): JsonResponse
    {
        $devices = Device::with('user:id,name,email,role')
            ->orderByDesc('last_seen_at')
            ->orderByDesc('id')
            ->get()
            ->map(fn (Device $d) => $this->payload($d));

        return response()->json(['devices' => $devices]);
    }

    public function stats(): JsonResponse
    {
        $total = Device::count();
        $active = Device::where('status', Device::STATUS_ACTIVE)->count();
        $pending = Device::where('status', Device::STATUS_PENDING)->count();
        $blocked = Device::where('status', Device::STATUS_BLOCKED)->count();
        $activeNow = Device::where('last_seen_at', '>=', now()->subMinutes(5))->count();
        $inUse = Device::where('last_seen_at', '>=', now()->subDays(30))->count();

        return response()->json([
            'total' => $total,
            'active' => $active,
            'pending' => $pending,
            'blocked' => $blocked,
            'active_now' => $activeNow,
            'in_use_30_days' => $inUse,
            'device_limit' => (int) config('kuotix.device_limit', 3),
        ]);
    }

    public function approve(Device $device): JsonResponse
    {
        $device->forceFill([
            'status' => Device::STATUS_ACTIVE,
            'blocked_at' => null,
            'blocked_reason' => null,
        ])->save();

        return response()->json(['device' => $this->payload($device->fresh('user'))]);
    }

    public function block(Request $request, Device $device): JsonResponse
    {
        $data = $request->validate([
            'reason' => ['nullable', 'string', 'max:255'],
        ]);

        DB::transaction(function () use ($device, $data) {
            $device->forceFill([
                'status' => Device::STATUS_BLOCKED,
                'blocked_at' => now(),
                'blocked_reason' => $data['reason'] ?? null,
            ])->save();

            // Revoke tokens bound to this device (and any legacy tokens without device binding for safety when blocking).
            PersonalAccessToken::query()->where('device_id', $device->id)->delete();
            $device->tokens()->delete();
        });

        return response()->json(['device' => $this->payload($device->fresh('user'))]);
    }

    public function unblock(Device $device): JsonResponse
    {
        $device->forceFill([
            'status' => Device::STATUS_ACTIVE,
            'blocked_at' => null,
            'blocked_reason' => null,
        ])->save();

        return response()->json(['device' => $this->payload($device->fresh('user'))]);
    }

    private function payload(Device $device): array
    {
        return [
            'id' => $device->id,
            'user' => $device->relationLoaded('user') && $device->user ? [
                'id' => $device->user->id,
                'name' => $device->user->name,
                'email' => $device->user->email,
                'role' => $device->user->role,
            ] : null,
            'user_id' => $device->user_id,
            'uuid' => $device->device_uuid,
            'device_uuid' => $device->device_uuid,
            'name' => $device->name,
            'model' => $device->model,
            'android_version' => $device->android_version,
            'app_version' => $device->app_version,
            'status' => $device->status,
            'first_seen_at' => $device->first_seen_at?->toISOString(),
            'last_seen_at' => $device->last_seen_at?->toISOString(),
            'blocked_at' => $device->blocked_at?->toISOString(),
            'blocked_reason' => $device->blocked_reason,
        ];
    }
}
