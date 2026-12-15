<?php

namespace App\Http\Middleware;

use App\Models\Device;
use Closure;
use Illuminate\Http\Request;
use Symfony\Component\HttpFoundation\Response;

class EnsureDeviceHeaderIsAllowed
{
    public function handle(Request $request, Closure $next): Response
    {
        $deviceUuid = $request->header('X-Device-Uuid');

        if (is_string($deviceUuid) && $deviceUuid !== '') {
            $device = Device::query()->where('device_uuid', $deviceUuid)->first();

            if ($device?->status === Device::STATUS_BLOCKED) {
                return response()->json([
                    'message' => 'This device is blocked.',
                    'code' => 'device_blocked',
                ], 403);
            }
        }

        return $next($request);
    }
}
