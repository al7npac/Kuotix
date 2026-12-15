<?php

namespace App\Http\Controllers\Api;

use App\Http\Controllers\Controller;
use App\Http\Requests\Auth\LoginRequest;
use App\Http\Requests\Auth\RegisterRequest;
use App\Models\Device;
use App\Models\User;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Hash;
use Illuminate\Validation\ValidationException;

class AuthController extends Controller
{
    public function register(RegisterRequest $request): JsonResponse
    {
        $data = $request->validated();

        $user = User::create([
            'name' => $data['name'],
            'email' => $data['email'],
            'password' => $data['password'],
            'role' => 'user',
        ]);

        [$device, $token] = $this->issueTokenForDevice($user, $data, 'register');

        return response()->json([
            'token' => $token,
            'user' => $this->userPayload($user),
            'device' => $this->devicePayload($device),
        ], 201);
    }

    public function login(LoginRequest $request): JsonResponse
    {
        $data = $request->validated();
        $user = User::where('email', $data['email'])->first();

        if (! $user || ! Hash::check($data['password'], $user->password)) {
            throw ValidationException::withMessages([
                'email' => ['The provided credentials are incorrect.'],
            ]);
        }

        [$device, $token] = $this->issueTokenForDevice($user, $data, 'login');

        return response()->json([
            'token' => $token,
            'user' => $this->userPayload($user),
            'device' => $this->devicePayload($device),
        ]);
    }

    public function logout(Request $request): JsonResponse
    {
        $token = $request->user()?->currentAccessToken();
        if ($token) {
            $token->delete();
        }

        return response()->json(['message' => 'Logged out.']);
    }

    /**
     * @param  array<string, mixed>  $data
     * @return array{0: Device, 1: string}
     */
    private function issueTokenForDevice(User $user, array $data, string $tokenName): array
    {
        $device = $this->resolveDevice($user, $data);

        if ($device->status === Device::STATUS_BLOCKED) {
            abort(response()->json([
                'message' => 'This device is blocked.',
                'code' => 'device_blocked',
            ], 403));
        }

        if ($device->status !== Device::STATUS_ACTIVE) {
            abort(response()->json([
                'message' => 'This device is pending approval.',
                'code' => 'device_pending',
                'device' => $this->devicePayload($device),
            ], 403));
        }

        $newToken = $user->createToken($tokenName);
        $newToken->accessToken->forceFill(['device_id' => $device->id])->save();

        $device->forceFill([
            'last_seen_at' => now(),
            'app_version' => $data['app_version'] ?? $device->app_version,
            'android_version' => $data['android_version'] ?? $device->android_version,
            'model' => $data['device_model'] ?? $data['model'] ?? $device->model,
            'name' => $data['device_name'] ?? $data['name'] ?? $device->name,
        ])->save();

        return [$device->fresh(), $newToken->plainTextToken];
    }

    /**
     * @param  array<string, mixed>  $data
     */
    private function resolveDevice(User $user, array $data): Device
    {
        $uuid = $data['device_uuid'];
        $device = Device::where('user_id', $user->id)->where('device_uuid', $uuid)->first();

        $attrs = [
            'name' => $data['device_name'] ?? $data['name'] ?? null,
            'model' => $data['device_model'] ?? $data['model'] ?? null,
            'android_version' => $data['android_version'] ?? null,
            'app_version' => $data['app_version'] ?? null,
            'last_seen_at' => now(),
        ];

        if ($device) {
            $device->fill($attrs)->save();

            return $device;
        }

        $isFirstOwnerDevice = $user->isOwner() && ! Device::where('user_id', $user->id)->exists();
        $limit = (int) config('kuotix.device_limit', 3);
        $activeOrPendingCount = Device::where('user_id', $user->id)
            ->whereIn('status', [Device::STATUS_ACTIVE, Device::STATUS_PENDING])
            ->count();
        $overLimit = $activeOrPendingCount >= $limit;

        $status = $isFirstOwnerDevice ? Device::STATUS_ACTIVE : Device::STATUS_PENDING;
        // If over limit, remains pending (and owner should be notified in a future phase).

        return Device::create(array_merge($attrs, [
            'user_id' => $user->id,
            'device_uuid' => $uuid,
            'status' => $status,
            'first_seen_at' => now(),
        ]));
    }

    private function userPayload(User $user): array
    {
        return [
            'id' => $user->id,
            'name' => $user->name,
            'email' => $user->email,
            'role' => $user->role,
        ];
    }

    private function devicePayload(Device $device): array
    {
        return [
            'id' => $device->id,
            'device_uuid' => $device->device_uuid,
            'name' => $device->name,
            'model' => $device->model,
            'android_version' => $device->android_version,
            'app_version' => $device->app_version,
            'status' => $device->status,
            'last_seen_at' => $device->last_seen_at?->toISOString(),
        ];
    }
}
