<?php

use Illuminate\Support\Facades\Cache;
use Illuminate\Support\Facades\Http;

it('exposes the current app version publicly', function () {
    $response = $this->getJson('/api/app/version');

    $response->assertOk()
        ->assertJsonPath('latest_version_name', '1.0.0')
        ->assertJsonPath('latest_version_code', 10000)
        ->assertJsonPath('min_version_code', 10000)
        ->assertJsonStructure([
            'latest_version_name',
            'latest_version_code',
            'min_version_code',
            'release_url',
            'apk_url',
            'apk_sha256',
            'notes',
        ]);
});

it('refreshes the cached version from GitHub when a token is configured', function () {
    Cache::flush();
    config()->set('services.github.token', 'read-only-token');
    config()->set('services.github.repo', 'al7npac/Kuotix');

    Http::fake([
        'api.github.com/repos/al7npac/Kuotix/releases/latest' => Http::response([
            'tag_name' => 'v1.5.0',
            'html_url' => 'https://github.com/al7npac/Kuotix/releases/tag/v1.5.0',
            'body' => 'Release de prueba',
            'assets' => [
                ['name' => 'app-release.apk', 'browser_download_url' => 'https://github.com/al7npac/Kuotix/releases/download/v1.5.0/app-release.apk'],
                ['name' => 'app-release.apk.sha256', 'browser_download_url' => 'https://github.com/al7npac/Kuotix/releases/download/v1.5.0/app-release.apk.sha256'],
            ],
        ]),
        'github.com/al7npac/Kuotix/releases/download/v1.5.0/app-release.apk.sha256' => Http::response(str_repeat('b', 64)),
    ]);

    $response = $this->getJson('/api/app/version');

    $response->assertOk()
        ->assertJsonPath('latest_version_name', '1.5.0')
        ->assertJsonPath('latest_version_code', 10500)
        ->assertJsonPath('min_version_code', 10500)
        ->assertJsonPath('apk_sha256', str_repeat('b', 64));
    $this->assertDatabaseHas('app_configs', ['latest_version_code' => 10500]);
});
