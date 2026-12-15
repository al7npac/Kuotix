<?php

namespace App\Http\Controllers\Api;

use App\Http\Controllers\Controller;
use App\Models\AppConfig;
use App\Services\GitHubReleaseService;
use Illuminate\Http\JsonResponse;

class AppVersionController extends Controller
{
    public function __construct(private readonly GitHubReleaseService $releases) {}

    public function show(): JsonResponse
    {
        $config = $this->releases->refresh(AppConfig::current());

        return response()->json([
            'latest_version_name' => $config->latest_version_name,
            'latest_version_code' => (int) $config->latest_version_code,
            'min_version_code' => (int) $config->min_version_code,
            'release_url' => $config->release_url,
            'apk_url' => $config->apk_url,
            'apk_sha256' => $config->apk_sha256,
            'notes' => $config->notes,
        ]);
    }
}
