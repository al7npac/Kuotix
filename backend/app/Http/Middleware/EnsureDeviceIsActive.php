<?php

namespace App\Http\Middleware;

use App\Models\Device;
use Closure;
use Illuminate\Http\Request;
use Symfony\Component\HttpFoundation\Response;

class EnsureDeviceIsActive
{
    public function handle(Request $request, Closure $next): Response
    {
        $user = $request->user();
        $token = $user?->currentAccessToken();

        // Only enforce for API token-authenticated requests.
        if (! $user || ! $token) {
            return $next($request);
        }

        $device = $token->device;
        if (! $device || $device->status !== Device::STATUS_ACTIVE) {
            if ($device && $device->status === Device::STATUS_BLOCKED) {
                // Revoke current token to be safe.
                $token->delete();
            }

            return response()->json([
                'message' => 'This device is blocked.',
                'code' => 'device_blocked',
            ], 403);
        }

        $device->forceFill(['last_seen_at' => now()])->saveQuietly();
        $request->attributes->set('currentDevice', $device);

        return $next($request);
    }
}
