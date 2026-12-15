<?php

namespace App\Http\Controllers\Api;

use App\Http\Controllers\Controller;
use App\Models\AppConfig;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Cache;

class ReleaseWebhookController extends Controller
{
    public function store(Request $request): JsonResponse
    {
        $secret = (string) config('app.release_webhook_secret');

        if ($secret === '') {
            return response()->json([
                'message' => 'Release webhook is not configured.',
                'code' => 'webhook_not_configured',
            ], 503);
        }

        $signature = (string) ($request->header('X-Kuotix-Signature') ?: $request->header('X-Hub-Signature-256', ''));
        $expected = 'sha256='.hash_hmac('sha256', $request->getContent(), $secret);

        if (! hash_equals($expected, $signature)) {
            return response()->json([
                'message' => 'Invalid webhook signature.',
                'code' => 'invalid_signature',
            ], 401);
        }

        $validated = $request->validate([
            'latest_version_name' => ['required', 'string', 'max:50'],
            'latest_version_code' => ['required', 'integer', 'min:1'],
            'min_version_code' => ['required', 'integer', 'min:1'],
            'release_url' => ['nullable', 'url', 'max:500'],
            'apk_url' => ['nullable', 'url', 'max:500'],
            'apk_sha256' => ['nullable', 'string', 'size:64', 'regex:/^[a-fA-F0-9]{64}$/'],
            'notes' => ['nullable', 'string'],
        ]);

        $config = AppConfig::current();
        $config->fill([
            'latest_version_name' => $validated['latest_version_name'],
            'latest_version_code' => $validated['latest_version_code'],
            'min_version_code' => $validated['min_version_code'],
            'release_url' => $validated['release_url'] ?? null,
            'apk_url' => $validated['apk_url'] ?? null,
            'apk_sha256' => isset($validated['apk_sha256']) ? strtolower($validated['apk_sha256']) : null,
            'notes' => $validated['notes'] ?? null,
        ])->save();

        Cache::forget('github.latest_release');

        return response()->json(['ok' => true]);
    }
}
