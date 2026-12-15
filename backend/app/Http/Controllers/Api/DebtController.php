<?php

namespace App\Http\Controllers\Api;

use App\Http\Controllers\Controller;
use App\Models\Debt;
use App\Models\DebtInstallment;
use App\Models\DebtPayment;
use App\Models\ExchangeRate;
use App\Services\LoanScheduleCalculator;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Carbon;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Str;

class DebtController extends Controller
{
    public function index(Request $request): JsonResponse
    {
        $user = $request->user();
        $this->applyLateFeesForUser($user->id);

        $debts = Debt::query()
            ->where('user_id', $user->id)
            ->with(['installments' => fn ($q) => $q->orderBy('number')])
            ->orderByDesc('updated_at')
            ->get()
            ->map(fn (Debt $debt) => $this->debtSummary($debt));

        return response()->json(['debts' => $debts]);
    }

    public function store(Request $request, LoanScheduleCalculator $calculator): JsonResponse
    {
        $data = $request->validate([
            'uuid' => ['nullable', 'uuid'],
            'direction' => ['required', 'in:owed_by_me,owed_to_me'],
            'person_name' => ['required', 'string', 'max:120'],
            'principal_amount' => ['required', 'numeric', 'min:0.01'],
            'currency' => ['required', 'string', 'max:10'],
            'interest_rate_percent' => ['required', 'numeric', 'min:0'],
            'rate_base' => ['required', 'in:annual,monthly'],
            'interest_type' => ['required', 'in:fixed_balance,simple,none'],
            'installments_count' => ['required', 'integer', 'min:1', 'max:360'],
            'periodicity' => ['required', 'in:monthly,biweekly,weekly'],
            'start_date' => ['required', 'date'],
            'late_fee_percent' => ['nullable', 'numeric', 'min:0'],
            'notes' => ['nullable', 'string'],
        ]);

        $user = $request->user();
        $schedule = $calculator->calculate(
            principal: $this->money($data['principal_amount']),
            interestRatePercent: (string) $data['interest_rate_percent'],
            rateBase: $data['rate_base'],
            interestType: $data['interest_type'],
            installmentsCount: (int) $data['installments_count'],
            periodicity: $data['periodicity'],
            startDate: Carbon::parse($data['start_date'])->toDateString(),
        );

        $debt = DB::transaction(function () use ($data, $user, $schedule) {
            $debt = Debt::create([
                'user_id' => $user->id,
                'uuid' => $data['uuid'] ?? (string) Str::uuid(),
                'direction' => $data['direction'],
                'person_name' => $data['person_name'],
                'principal_amount' => $this->money($data['principal_amount']),
                'currency' => strtoupper($data['currency']),
                'interest_rate_percent' => $data['interest_rate_percent'],
                'rate_base' => $data['rate_base'],
                'interest_type' => $data['interest_type'],
                'installments_count' => $data['installments_count'],
                'periodicity' => $data['periodicity'],
                'start_date' => Carbon::parse($data['start_date'])->toDateString(),
                'late_fee_percent' => $data['late_fee_percent'] ?? 0,
                'notes' => $data['notes'] ?? null,
                'installment_amount' => $schedule['installment_amount'],
                'total_payable' => $schedule['total_payable'],
                'total_interest' => $schedule['total_interest'],
            ]);

            foreach ($schedule['installments'] as $row) {
                DebtInstallment::create([
                    'user_id' => $user->id,
                    'debt_id' => $debt->id,
                    'debt_uuid' => $debt->uuid,
                    'uuid' => (string) Str::uuid(),
                    'number' => $row['number'],
                    'due_date' => $row['due_date'],
                    'amount' => $row['amount'],
                    'principal_component' => $row['principal'],
                    'interest_component' => $row['interest'],
                    'balance_after' => $row['balance_after'],
                    'status' => 'pending',
                ]);
            }

            return $debt->load('installments');
        });

        return response()->json(['debt' => $this->debtDetail($debt)], 201);
    }

    public function show(Request $request, string $uuid): JsonResponse
    {
        $user = $request->user();
        $this->applyLateFeesForUser($user->id);
        $debt = Debt::where('user_id', $user->id)->where('uuid', $uuid)->with(['installments' => fn ($q) => $q->orderBy('number'), 'payments' => fn ($q) => $q->orderByDesc('paid_at')])->firstOrFail();

        return response()->json(['debt' => $this->debtDetail($debt)]);
    }

    public function payInstallment(Request $request, string $uuid, string $installmentUuid): JsonResponse
    {
        $data = $request->validate([
            'amount' => ['nullable', 'numeric', 'min:0.01'],
            'currency' => ['nullable', 'string', 'max:10'],
            'rate_used' => ['nullable', 'numeric', 'min:0.00000001'],
            'paid_at' => ['nullable', 'date'],
            'notes' => ['nullable', 'string'],
        ]);

        $user = $request->user();
        $this->applyLateFeesForUser($user->id);

        $debt = Debt::where('user_id', $user->id)->where('uuid', $uuid)->firstOrFail();
        $installment = DebtInstallment::where('user_id', $user->id)
            ->where('debt_id', $debt->id)
            ->where('uuid', $installmentUuid)
            ->firstOrFail();

        if ($installment->status === 'paid') {
            return response()->json(['message' => 'Installment already paid.'], 422);
        }

        // Full payment only (phase assumption)
        $payment = DB::transaction(function () use ($data, $user, $debt, $installment) {
            $installment->status = 'paid';
            $installment->paid_at = isset($data['paid_at']) ? Carbon::parse($data['paid_at']) : now();
            $installment->save();

            $currency = strtoupper((string) ($data['currency'] ?? $debt->currency));
            $amount = $this->money($data['amount'] ?? $installment->amount);

            // Basic currency conversion using latest cached rates (Bs per USD/EUR). VES base = 1.
            $rateUsed = $data['rate_used'] ?? $this->resolveRateUsed($currency, $debt->currency);
            $amountInDebtCurrency = $this->convertAmount($amount, $currency, $debt->currency, (string) $rateUsed);

            // Full installment payments only (phase assumption). Store the original paid amount/currency + rate used.
            // If currencies differ, keep payment record in paid currency but ensure installment is fully settled.
            if (bccomp($amountInDebtCurrency, $this->money($installment->amount), 2) < 0) {
                // Allow small rounding tolerance by treating near-equal as full; otherwise reject partial.
                $diff = bcsub($this->money($installment->amount), $amountInDebtCurrency, 2);
                if (bccomp($diff, '0.05', 2) === 1) {
                    abort(response()->json([
                        'message' => 'Partial payments are not supported yet. Pay the full installment amount.',
                        'code' => 'partial_payment_not_supported',
                    ], 422));
                }
            }

            return DebtPayment::create([
                'user_id' => $user->id,
                'debt_id' => $debt->id,
                'debt_uuid' => $debt->uuid,
                'installment_id' => $installment->id,
                'installment_uuid' => $installment->uuid,
                'uuid' => (string) Str::uuid(),
                'amount' => $amount,
                'currency' => $currency,
                'rate_used' => $rateUsed,
                'paid_at' => $installment->paid_at,
                'notes' => $data['notes'] ?? null,
            ]);
        });

        $debt->load(['installments' => fn ($q) => $q->orderBy('number'), 'payments' => fn ($q) => $q->orderByDesc('paid_at')]);

        return response()->json([
            'payment' => [
                'uuid' => $payment->uuid,
                'installment_uuid' => $payment->installment_uuid,
                'amount' => (string) $payment->amount,
                'currency' => $payment->currency,
                'rate_used' => (string) $payment->rate_used,
                'paid_at' => $payment->paid_at?->toISOString(),
            ],
            'debt' => $this->debtDetail($debt),
        ]);
    }

    private function applyLateFeesForUser(int $userId): void
    {
        $today = now()->startOfDay();
        $overdue = DebtInstallment::query()
            ->where('user_id', $userId)
            ->where('status', 'pending')
            ->whereDate('due_date', '<', $today)
            ->get();

        foreach ($overdue as $inst) {
            $debt = Debt::where('id', $inst->debt_id)->first();
            if (! $debt) {
                continue;
            }
            $updates = ['status' => 'late'];
            if (is_null($inst->late_fee_applied_at) && (float) $debt->late_fee_percent > 0) {
                $fee = bcmul((string) $inst->amount, bcdiv((string) $debt->late_fee_percent, '100', 8), 6);
                $fee = $this->money($fee);
                $updates['late_fee_amount'] = $fee;
                $updates['amount'] = $this->money(bcadd((string) $inst->amount, $fee, 6));
                $updates['late_fee_applied_at'] = now();
            } elseif (is_null($inst->late_fee_applied_at)) {
                $updates['late_fee_applied_at'] = now(); // mark processed, no fee configured
            }
            $inst->fill($updates)->save();
        }
    }

    private function debtSummary(Debt $debt): array
    {
        $installments = $debt->installments;
        $paid = $installments->where('status', 'paid');
        $remaining = $installments->whereIn('status', ['pending', 'late'])->sum(fn ($i) => (float) $i->amount);
        $next = $installments->whereIn('status', ['pending', 'late'])->sortBy('due_date')->sortBy('number')->first();
        $currentNumber = $next?->number ?? $installments->count();
        $status = $this->debtStatusLabel($next);

        return [
            'uuid' => $debt->uuid,
            'direction' => $debt->direction,
            'person_name' => $debt->person_name,
            'currency' => $debt->currency,
            'installment_amount' => (string) $debt->installment_amount,
            'interest_rate_percent' => (string) $debt->interest_rate_percent,
            'remaining_amount' => $this->money($remaining),
            'current_installment_number' => $currentNumber,
            'installments_count' => $debt->installments_count,
            'progress_paid' => $paid->count(),
            'status_label' => $status,
            'next_due_date' => $next?->due_date?->toDateString(),
            'installments' => $installments->map(fn (DebtInstallment $i) => [
                'uuid' => $i->uuid,
                'number' => $i->number,
                'due_date' => $i->due_date?->toDateString(),
                'amount' => (string) $i->amount,
                'status' => $i->status,
            ])->values(),
        ];
    }

    private function debtDetail(Debt $debt): array
    {
        return array_merge($this->debtSummary($debt), [
            'principal_amount' => (string) $debt->principal_amount,
            'rate_base' => $debt->rate_base,
            'interest_type' => $debt->interest_type,
            'periodicity' => $debt->periodicity,
            'start_date' => $debt->start_date?->toDateString(),
            'late_fee_percent' => (string) $debt->late_fee_percent,
            'notes' => $debt->notes,
            'total_payable' => (string) $debt->total_payable,
            'total_interest' => (string) $debt->total_interest,
            'installments' => $debt->installments->map(fn (DebtInstallment $i) => [
                'uuid' => $i->uuid,
                'number' => $i->number,
                'due_date' => $i->due_date?->toDateString(),
                'amount' => (string) $i->amount,
                'principal_component' => (string) $i->principal_component,
                'interest_component' => (string) $i->interest_component,
                'balance_after' => (string) $i->balance_after,
                'status' => $i->status,
                'paid_at' => $i->paid_at?->toISOString(),
                'late_fee_amount' => (string) $i->late_fee_amount,
            ])->values(),
            'payments' => $debt->payments?->map(fn (DebtPayment $p) => [
                'uuid' => $p->uuid,
                'installment_uuid' => $p->installment_uuid,
                'amount' => (string) $p->amount,
                'currency' => $p->currency,
                'rate_used' => (string) $p->rate_used,
                'paid_at' => $p->paid_at?->toISOString(),
                'notes' => $p->notes,
            ])->values() ?? [],
        ]);
    }

    private function debtStatusLabel($next): string
    {
        if (! $next) {
            return 'Al día';
        }
        $today = now()->startOfDay();
        $due = Carbon::parse($next->due_date)->startOfDay();
        if ($due->lt($today)) {
            return 'Atrasada';
        }
        $days = $today->diffInDays($due, false);
        if ($days === 0) {
            return 'Vence hoy';
        }
        if ($days <= 7) {
            return 'Vence en '.$days.' días';
        }

        return 'Al día';
    }

    private function money(mixed $value): string
    {
        return number_format((float) $value, 2, '.', '');
    }

    private function resolveRateUsed(string $paymentCurrency, string $debtCurrency): string
    {
        $paymentCurrency = strtoupper($paymentCurrency);
        $debtCurrency = strtoupper($debtCurrency);
        if ($paymentCurrency === $debtCurrency) {
            return '1.00000000';
        }
        $paymentToVes = $this->currencyToVesRate($paymentCurrency);
        $debtToVes = $this->currencyToVesRate($debtCurrency);
        if (bccomp($debtToVes, '0', 8) === 0) {
            return '1.00000000';
        }

        return bcdiv($paymentToVes, $debtToVes, 8);
    }

    private function convertAmount(string $amount, string $fromCurrency, string $toCurrency, string $rateUsed): string
    {
        if (strtoupper($fromCurrency) === strtoupper($toCurrency)) {
            return $this->money($amount);
        }

        return $this->money(bcmul((string) $amount, (string) $rateUsed, 8));
    }

    private function currencyToVesRate(string $currency): string
    {
        $currency = strtoupper($currency);
        if ($currency === 'VES' || $currency === 'BS') {
            return '1.00000000';
        }

        $rate = ExchangeRate::query()
            ->where('currency', $currency)
            ->where('source', 'oficial')
            ->orderByDesc('fetched_at')
            ->orderByDesc('id')
            ->value('average');

        if ($rate === null) {
            $rate = ExchangeRate::query()
                ->where('currency', $currency)
                ->orderByDesc('fetched_at')
                ->orderByDesc('id')
                ->value('average');
        }

        return $rate !== null ? (string) $rate : '1.00000000';
    }
}
