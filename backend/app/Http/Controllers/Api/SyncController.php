<?php

namespace App\Http\Controllers\Api;

use App\Http\Controllers\Controller;
use App\Models\Category;
use App\Models\Transaction;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Carbon;
use Illuminate\Support\Facades\DB;

class SyncController extends Controller
{
    public function push(Request $request): JsonResponse
    {
        $data = $request->validate([
            'categories' => ['sometimes', 'array'],
            'categories.*.uuid' => ['required', 'uuid'],
            'categories.*.name' => ['required', 'string', 'max:100'],
            'categories.*.kind' => ['required', 'in:income,expense'],
            'categories.*.updated_at' => ['required', 'date'],
            'categories.*.deleted_at' => ['nullable', 'date'],

            'transactions' => ['sometimes', 'array'],
            'transactions.*.uuid' => ['required', 'uuid'],
            'transactions.*.type' => ['required', 'in:income,expense'],
            'transactions.*.amount' => ['required', 'numeric', 'min:0.01'],
            'transactions.*.currency' => ['required', 'string', 'max:10'],
            'transactions.*.rate_used' => ['required', 'numeric', 'min:0.00000001'],
            'transactions.*.category_uuid' => ['nullable', 'uuid'],
            'transactions.*.note' => ['nullable', 'string'],
            'transactions.*.occurred_at' => ['required', 'date'],
            'transactions.*.updated_at' => ['required', 'date'],
            'transactions.*.deleted_at' => ['nullable', 'date'],
        ]);

        $user = $request->user();
        $now = now();

        DB::transaction(function () use ($data, $user) {
            foreach (($data['categories'] ?? []) as $item) {
                $this->upsertCategory($user->id, $item);
            }
            foreach (($data['transactions'] ?? []) as $item) {
                $this->upsertTransaction($user->id, $item);
            }
        });

        return response()->json([
            'ok' => true,
            'server_time' => $now->toISOString(),
        ]);
    }

    public function pull(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'since' => ['nullable', 'date'],
        ]);
        $user = $request->user();
        $since = isset($validated['since']) ? Carbon::parse($validated['since']) : null;

        $categoriesQuery = Category::withTrashed()->where('user_id', $user->id);
        $transactionsQuery = Transaction::withTrashed()->where('user_id', $user->id);

        if ($since) {
            $categoriesQuery->where('updated_at', '>', $since);
            $transactionsQuery->where('updated_at', '>', $since);
        }

        $categories = $categoriesQuery->orderBy('updated_at')->get()->map(fn (Category $c) => [
            'uuid' => $c->uuid,
            'name' => $c->name,
            'kind' => $c->kind,
            'updated_at' => $c->updated_at?->toISOString(),
            'deleted_at' => $c->deleted_at?->toISOString(),
        ])->values();

        $transactions = $transactionsQuery->orderBy('updated_at')->get()->map(fn (Transaction $t) => [
            'uuid' => $t->uuid,
            'type' => $t->type,
            'amount' => (string) $t->amount,
            'currency' => $t->currency,
            'rate_used' => (string) $t->rate_used,
            'category_uuid' => $t->category_uuid,
            'note' => $t->note,
            'occurred_at' => $t->occurred_at?->toISOString(),
            'updated_at' => $t->updated_at?->toISOString(),
            'deleted_at' => $t->deleted_at?->toISOString(),
        ])->values();

        return response()->json([
            'server_time' => now()->toISOString(),
            'categories' => $categories,
            'transactions' => $transactions,
        ]);
    }

    private function upsertCategory(int $userId, array $item): void
    {
        $incomingUpdatedAt = Carbon::parse($item['updated_at']);
        $existing = Category::withTrashed()->where('uuid', $item['uuid'])->first();

        if ($existing && $existing->user_id !== $userId) {
            abort(403, 'Category UUID belongs to another user.');
        }

        if ($existing && $existing->updated_at && $existing->updated_at->gte($incomingUpdatedAt)) {
            return; // conflict: keep latest
        }

        $payload = [
            'user_id' => $userId,
            'uuid' => $item['uuid'],
            'name' => $item['name'],
            'kind' => $item['kind'],
            'updated_at' => $incomingUpdatedAt,
            'created_at' => $existing?->created_at ?? $incomingUpdatedAt,
        ];

        if (! $existing) {
            $model = new Category;
            $model->forceFill(collect($payload)->except(['updated_at', 'created_at'])->all());
            $model->created_at = $payload['created_at'];
            $model->updated_at = $payload['updated_at'];
            $model->deleted_at = ! empty($item['deleted_at']) ? Carbon::parse($item['deleted_at']) : null;
            $model->timestamps = false;
            $model->save();

            return;
        }

        $existing->forceFill(collect($payload)->except(['updated_at', 'created_at'])->all());
        $existing->updated_at = $incomingUpdatedAt;
        $existing->deleted_at = ! empty($item['deleted_at']) ? Carbon::parse($item['deleted_at']) : null;
        $existing->timestamps = false;
        $existing->save();
    }

    private function upsertTransaction(int $userId, array $item): void
    {
        $incomingUpdatedAt = Carbon::parse($item['updated_at']);
        $existing = Transaction::withTrashed()->where('uuid', $item['uuid'])->first();

        if ($existing && $existing->user_id !== $userId) {
            abort(403, 'Transaction UUID belongs to another user.');
        }

        if ($existing && $existing->updated_at && $existing->updated_at->gte($incomingUpdatedAt)) {
            return; // conflict: keep latest
        }

        $categoryId = null;
        if (! empty($item['category_uuid'])) {
            $categoryId = Category::withTrashed()
                ->where('user_id', $userId)
                ->where('uuid', $item['category_uuid'])
                ->value('id');
        }

        $attrs = [
            'user_id' => $userId,
            'uuid' => $item['uuid'],
            'type' => $item['type'],
            'amount' => $item['amount'],
            'currency' => $item['currency'],
            'rate_used' => $item['rate_used'],
            'category_id' => $categoryId,
            'category_uuid' => $item['category_uuid'] ?? null,
            'note' => $item['note'] ?? null,
            'occurred_at' => Carbon::parse($item['occurred_at']),
        ];

        if (! $existing) {
            $model = new Transaction;
            $model->forceFill($attrs);
            $model->created_at = $incomingUpdatedAt;
            $model->updated_at = $incomingUpdatedAt;
            $model->deleted_at = ! empty($item['deleted_at']) ? Carbon::parse($item['deleted_at']) : null;
            $model->timestamps = false;
            $model->save();

            return;
        }

        $existing->forceFill($attrs);
        $existing->updated_at = $incomingUpdatedAt;
        $existing->deleted_at = ! empty($item['deleted_at']) ? Carbon::parse($item['deleted_at']) : null;
        $existing->timestamps = false;
        $existing->save();
    }
}
