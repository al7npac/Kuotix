<?php

use App\Models\AppConfig;

function releasePayload(array $overrides = []): array
{
    return array_merge([
        'latest_version_name' => '1.5.0',
        'latest_version_code' => 10500,
        'min_version_code' => 10100,
        'release_url' => 'https://github.com/al7npac/Kuotix/releases/tag/v1.5.0',
        'apk_url' => 'https://github.com/al7npac/Kuotix/releases/download/v1.5.0/app-release.apk',
        'apk_sha256' => str_repeat('a', 64),
        'notes' => "Novedades de prueba\n- Correcciones",
    ], $overrides);
}

function signedReleaseRequest($test, array $payload, string $secret)
{
    $json = json_encode($payload, JSON_UNESCAPED_SLASHES);

    return $test->call(
        'POST',
        '/api/webhooks/release',
        [],
        [],
        [],
        [
            'CONTENT_TYPE' => 'application/json',
            'HTTP_X_KUOTIX_SIGNATURE' => 'sha256='.hash_hmac('sha256', $json, $secret),
        ],
        $json
    );
}

it('updates app config from a signed release webhook', function () {
    config()->set('app.release_webhook_secret', 'test-webhook-secret');
    $payload = releasePayload();

    $response = signedReleaseRequest($this, $payload, 'test-webhook-secret');

    $response->assertOk()->assertJsonPath('ok', true);
    $this->assertDatabaseHas('app_configs', [
        'latest_version_name' => '1.5.0',
        'latest_version_code' => 10500,
        'min_version_code' => 10100,
        'apk_sha256' => str_repeat('a', 64),
    ]);
    expect(AppConfig::current()->notes)->toContain('Novedades de prueba');
});

it('rejects a webhook with an invalid signature', function () {
    config()->set('app.release_webhook_secret', 'test-webhook-secret');

    $response = signedReleaseRequest($this, releasePayload(), 'wrong-secret');

    $response->assertStatus(401)->assertJsonPath('code', 'invalid_signature');
    expect(AppConfig::current()->latest_version_code)->toBe(10000);
});

it('returns 503 when the webhook secret is not configured', function () {
    config()->set('app.release_webhook_secret', null);

    $response = signedReleaseRequest($this, releasePayload(), 'test-webhook-secret');

    $response->assertStatus(503)->assertJsonPath('code', 'webhook_not_configured');
});
