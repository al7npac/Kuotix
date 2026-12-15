<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Model;

class AppConfig extends Model
{
    protected $fillable = [
        'latest_version_name',
        'latest_version_code',
        'min_version_code',
        'release_url',
        'apk_url',
        'apk_sha256',
        'notes',
    ];

    protected function casts(): array
    {
        return [
            'latest_version_code' => 'integer',
            'min_version_code' => 'integer',
        ];
    }

    public static function current(): self
    {
        return static::query()->firstOrCreate([], [
            'latest_version_name' => '1.0.0',
            'latest_version_code' => 10000,
            'min_version_code' => 10000,
            'release_url' => null,
            'apk_url' => null,
            'apk_sha256' => null,
            'notes' => null,
        ]);
    }
}
