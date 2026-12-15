<?php

namespace App\Console\Commands;

use App\Models\ExchangeRate;
use Illuminate\Console\Command;
use Illuminate\Support\Carbon;
use Illuminate\Support\Facades\Http;
use Illuminate\Support\Facades\Log;

class FetchExchangeRates extends Command
{
    protected $signature = 'rates:fetch';

    protected $description = 'Fetch official exchange rates from ve.dolarapi.com and store them';

    public function handle(): int
    {
        $url = (string) config('kuotix.rates_url');

        try {
            $response = Http::timeout(10)
                ->retry(2, 500)
                ->acceptJson()
                ->get($url);
        } catch (\Throwable $e) {
            Log::warning('rates:fetch failed (request)', ['error' => $e->getMessage(), 'url' => $url]);
            $this->warn('Rates fetch failed (network). Keeping last stored rates.');

            return self::SUCCESS;
        }

        if (! $response->ok()) {
            Log::warning('rates:fetch failed (status)', ['status' => $response->status(), 'url' => $url]);
            $this->warn('Rates fetch failed (HTTP '.$response->status().'). Keeping last stored rates.');

            return self::SUCCESS;
        }

        $items = $response->json();
        if (! is_array($items)) {
            Log::warning('rates:fetch invalid payload', ['url' => $url]);
            $this->warn('Rates fetch failed (invalid payload). Keeping last stored rates.');

            return self::SUCCESS;
        }

        $stored = 0;
        $fetchedAt = now();

        foreach ($items as $item) {
            if (! is_array($item)) {
                continue;
            }

            $currency = strtoupper((string) ($item['moneda'] ?? ''));
            $source = (string) ($item['fuente'] ?? '');
            $average = $item['promedio'] ?? null;

            if ($currency === '' || $source === '' || $average === null || ! is_numeric($average)) {
                continue;
            }

            $sourceUpdatedAt = null;
            if (! empty($item['fechaActualizacion'])) {
                try {
                    $sourceUpdatedAt = Carbon::parse((string) $item['fechaActualizacion']);
                } catch (\Throwable) {
                    $sourceUpdatedAt = null;
                }
            }

            ExchangeRate::create([
                'currency' => $currency,
                'source' => $source,
                'name' => isset($item['nombre']) ? (string) $item['nombre'] : null,
                'buy' => is_numeric($item['compra'] ?? null) ? $item['compra'] : null,
                'sell' => is_numeric($item['venta'] ?? null) ? $item['venta'] : null,
                'average' => $average,
                'source_updated_at' => $sourceUpdatedAt,
                'fetched_at' => $fetchedAt,
            ]);
            $stored++;
        }

        if ($stored === 0) {
            Log::warning('rates:fetch no valid rates', ['url' => $url]);
            $this->warn('No valid rates found. Keeping last stored rates.');

            return self::SUCCESS;
        }

        $this->info("Stored {$stored} rates.");

        return self::SUCCESS;
    }
}
