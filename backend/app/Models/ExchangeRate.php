<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Factories\HasFactory;
use Illuminate\Database\Eloquent\Model;

class ExchangeRate extends Model
{
    use HasFactory;

    protected $fillable = [
        'currency',
        'source',
        'name',
        'buy',
        'sell',
        'average',
        'source_updated_at',
        'fetched_at',
    ];

    protected function casts(): array
    {
        return [
            'buy' => 'decimal:8',
            'sell' => 'decimal:8',
            'average' => 'decimal:8',
            'source_updated_at' => 'datetime',
            'fetched_at' => 'datetime',
        ];
    }
}
