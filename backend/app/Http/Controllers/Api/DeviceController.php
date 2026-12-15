<?php

namespace App\Http\Controllers\Api;

use App\Http\Controllers\Controller;
use App\Http\Requests\Device\HeartbeatRequest;
use App\Http\Requests\Device\RegisterDeviceRequest;
use App\Models\Device;
use Illuminate\Http\JsonResponse;

class DeviceController extends Controller
{
    public function register(RegisterDeviceRequest $request): JsonResponse
    {
        $user = $request->user();
        $data = $request->validated();

        $device = Device::where('user_id', $user->id)
            ->where('device_uuid', $data['device_uuid'])
            ->first();

        $attrs = [
            'name' => $data['name'] ?? null,
            'model' => $data['model'] ?? null,
            'android_version' => $data['android_version'] ?? null,
            'app_version' => $data['app_version'] ?? null,
            'last_seen_at' => now(),
        ];

        if ($device) {
            $device->fill($attrs)->save();
        } else {
            $isFirstOwnerDevice = $user->isOwner() && ! Device::where('user_id', $user->id)->exists();
            $limit = (int) config('kuotix.device_limit', 3);
            $count = Device::where('user_id', $user->id)
                ->whereIn('status', [Device::STATUS_ACTIVE, Device::STATUS_PENDING])
                ->count();
            $status = $isFirstOwnerDevice ? Device::STATUS_ACTIVE : Device::STATUS_PENDING;
            // if over limit, stays pending

            $device = Device::create(array_merge($attrs, [
                'user_id' => $user->id,
                'device_uuid' => $data['device_uuid'],
                'status' => $status,
                'first_seen_at' => now(),
            ]));
        }

        // Bind current token to this device if not bound.
        $token = $user->currentAccessToken();
        if ($token && ! $token->device_id) {
            $token->forceFill(['device_id' => $device->id])->save();
        }

        return response()->json([
            'device' => $this->payload($device),
        ], $device->wasRecentlyCreated ? 201 : 200);
    }

    public function heartbeat(HeartbeatRequest $request): JsonResponse
    {
        $device = $request->attributes->get('currentDevice');
        if (! $device) {
            return response()->json([
                'message' => 'Device context missing.',
                'code' => 'device_context_missing',
            ], 400);
        }

        $device->forceFill([
            'last_seen_at' => now(),
            'app_version' => $request->validated('app_version') ?? $device->app_version,
        ])->save();

        return response()->json(['device' => $this->payload($device->fresh())]);
    }

    private function payload(Device $device): array
    {
        return [
            'id' => $device->id,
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
