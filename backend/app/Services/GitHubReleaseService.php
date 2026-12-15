<?php

namespace App\Services;

use App\Models\AppConfig;
use Illuminate\Support\Facades\Cache;
use Illuminate\Support\Facades\Http;

class GitHubReleaseService
{
    public function refresh(AppConfig $config): AppConfig
    {
        $token = (string) config('services.github.token');
        $repo = (string) config('services.github.repo');

        if ($token === '' || $repo === '') {
            return $config;
        }

        $release = Cache::remember('github.latest_release', now()->addHours(6), function () use ($token, $repo): ?array {
            $response = Http::withToken($token)
                ->withHeaders(['Accept' => 'application/vnd.github+json'])
                ->get("https://api.github.com/repos/{$repo}/releases/latest");

            if (! $response->successful()) {
                return null;
            }

            $data = $response->json();

            return is_array($data) ? $data : null;
        });

        if (! is_array($release)) {
            return $config;
        }

        $tag = (string) data_get($release, 'tag_name', '');
        $version = ltrim($tag, 'v');

        if (! preg_match('/^\d+\.\d+\.\d+$/', $version)) {
            return $config;
        }

        [$major, $minor, $patch] = array_map('intval', explode('.', $version));
        $versionCode = $major * 10000 + $minor * 100 + $patch;

        $assets = data_get($release, 'assets', []);
        $apkAsset = collect($assets)->firstWhere('name', 'app-release.apk');
        $shaAsset = collect($assets)->firstWhere('name', 'app-release.apk.sha256');

        $sha256 = null;
        if (is_array($shaAsset)) {
            $shaResponse = Http::withToken($token)
                ->withHeaders(['Accept' => 'application/octet-stream'])
                ->get((string) data_get($shaAsset, 'browser_download_url'));

            if ($shaResponse->successful()) {
                $candidate = trim($shaResponse->body());
                $sha256 = preg_match('/^[a-fA-F0-9]{64}$/', $candidate) ? strtolower($candidate) : null;
            }
        }

        $config->fill([
            'latest_version_name' => $version,
            'latest_version_code' => $versionCode,
            'min_version_code' => $versionCode,
            'release_url' => data_get($release, 'html_url', $config->release_url),
            'apk_url' => is_array($apkAsset) ? data_get($apkAsset, 'browser_download_url') : $config->apk_url,
            'apk_sha256' => $sha256 ?? $config->apk_sha256,
            'notes' => data_get($release, 'body', $config->notes),
        ])->save();

        return $config;
    }
}
