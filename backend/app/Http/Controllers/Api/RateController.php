<?php

namespace App\Http\Controllers\Api;

use App\Http\Controllers\Controller;
use App\Models\ExchangeRate;
use Illuminate\Http\JsonResponse;

class RateController extends Controller
{
    public function index(): JsonResponse
    {
        $latest = ExchangeRate::query()
            ->orderByDesc('fetched_at')
            ->orderByDesc('id')
            ->get()
            ->groupBy(fn (ExchangeRate $rate) => $rate->currency.'|'.$rate->source)
            ->map(fn ($group) => $group->first())
            ->values()
            ->map(fn (ExchangeRate $rate) => [
                'currency' => $rate->currency,
                'source' => $rate->source,
                'name' => $rate->name,
                'buy' => $rate->buy !== null ? (float) $rate->buy : null,
                'sell' => $rate->sell !== null ? (float) $rate->sell : null,
                'average' => (float) $rate->average,
                'source_updated_at' => $rate->source_updated_at?->toISOString(),
                'fetched_at' => $rate->fetched_at?->toISOString(),
            ]);

        return response()->json([
            'rates' => $latest,
        ]);
    }
}
