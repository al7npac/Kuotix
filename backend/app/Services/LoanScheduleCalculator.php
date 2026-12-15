<?php

namespace App\Services;

use Carbon\CarbonImmutable;
use InvalidArgumentException;

class LoanScheduleCalculator
{
    /**
     * @return array{
     *   installment_amount:string,
     *   total_payable:string,
     *   total_interest:string,
     *   installments: array<int, array{number:int,due_date:string,amount:string,principal:string,interest:string,balance_after:string}>
     * }
     */
    public function calculate(
        string $principal,
        string $interestRatePercent,
        string $rateBase, // annual|monthly
        string $interestType, // fixed_balance|simple|none
        int $installmentsCount,
        string $periodicity, // monthly|biweekly|weekly
        string $startDate
    ): array {
        if ($installmentsCount < 1) {
            throw new InvalidArgumentException('Installments count must be >= 1');
        }

        $P = $this->dec($principal);
        $ratePct = $this->dec($interestRatePercent);
        $r = $this->periodRate($ratePct, $rateBase, $periodicity);
        $start = CarbonImmutable::parse($startDate)->startOfDay();

        return match ($interestType) {
            'none' => $this->noInterest($P, $installmentsCount, $start, $periodicity),
            'simple' => $this->simpleInterest($P, $ratePct, $rateBase, $installmentsCount, $start, $periodicity),
            'fixed_balance' => $this->fixedBalance($P, $r, $installmentsCount, $start, $periodicity),
            default => throw new InvalidArgumentException('Invalid interest type'),
        };
    }

    private function periodRate(string $ratePct, string $rateBase, string $periodicity): string
    {
        $rate = bcdiv($ratePct, '100', 12); // decimal
        $periodsPerYear = match ($periodicity) {
            'monthly' => '12',
            'biweekly' => '26',
            'weekly' => '52',
            default => throw new InvalidArgumentException('Invalid periodicity'),
        };
        $periodsPerMonth = match ($periodicity) {
            'monthly' => '1',
            'biweekly' => (string) (26 / 12),
            'weekly' => (string) (52 / 12),
            default => throw new InvalidArgumentException('Invalid periodicity'),
        };

        return match ($rateBase) {
            'annual' => bcdiv($rate, $periodsPerYear, 12),
            'monthly' => bcdiv($rate, $periodsPerMonth, 12),
            default => throw new InvalidArgumentException('Invalid rate base'),
        };
    }

    private function fixedBalance(string $P, string $r, int $n, CarbonImmutable $start, string $periodicity): array
    {
        if (bccomp($r, '0', 12) === 0) {
            return $this->noInterest($P, $n, $start, $periodicity);
        }

        $onePlusR = bcadd('1', $r, 12);
        $pow = $this->powDecimal($onePlusR, $n);
        // C = P*r/(1 - (1+r)^-n)
        $denom = bcsub('1', bcdiv('1', $pow, 12), 12);
        $payment = bcdiv(bcmul($P, $r, 12), $denom, 12);
        $payment = $this->floorMoney($payment);

        $balance = $P;
        $rows = [];
        $totalInterest = '0.00';
        $totalPayable = '0.00';

        for ($i = 1; $i <= $n; $i++) {
            $interest = $this->roundMoney(bcmul($balance, $r, 12));
            $principalPart = bcsub($payment, $interest, 2);

            if ($i === $n) {
                $principalPart = $this->roundMoney($balance);
                $interest = $this->roundMoney(bcsub($payment, $principalPart, 2));
                if (bccomp($interest, '0.00', 2) === -1) {
                    $interest = '0.00';
                    $amount = $this->roundMoney($principalPart);
                } else {
                    $amount = $payment;
                }
                $balanceAfter = '0.00';
            } else {
                $amount = $payment;
                $balanceAfterRaw = bcsub($balance, $principalPart, 6);
                if (bccomp($balanceAfterRaw, '0', 6) === -1) {
                    $balanceAfterRaw = '0';
                }
                $balanceAfter = $this->roundMoney($balanceAfterRaw);
            }

            $balance = $i === $n ? '0.00' : $balanceAfter;
            $totalInterest = bcadd($totalInterest, $interest, 2);
            $totalPayable = bcadd($totalPayable, $amount, 2);

            $rows[] = [
                'number' => $i,
                'due_date' => $this->addPeriod($start, $periodicity, $i)->toDateString(),
                'amount' => $amount,
                'principal' => $this->roundMoney($principalPart),
                'interest' => $interest,
                'balance_after' => $balanceAfter,
            ];
        }

        // Ensure exact zero by adjusting last row if tiny drift appears
        $rows = $this->normalizeLastRow($rows, $P);

        $totalPayable = '0.00';
        $totalInterest = '0.00';
        foreach ($rows as $row) {
            $totalPayable = bcadd($totalPayable, $row['amount'], 2);
            $totalInterest = bcadd($totalInterest, $row['interest'], 2);
        }

        return [
            'installment_amount' => $rows[0]['amount'],
            'total_payable' => $this->roundMoney($totalPayable),
            'total_interest' => $this->roundMoney($totalInterest),
            'installments' => $rows,
        ];
    }

    private function simpleInterest(string $P, string $ratePct, string $rateBase, int $n, CarbonImmutable $start, string $periodicity): array
    {
        $rate = bcdiv($ratePct, '100', 12);
        $timeYears = $this->timeYears($n, $periodicity, $rateBase);
        $totalInterest = $this->roundMoney(bcmul(bcmul($P, $rate, 12), $timeYears, 12));
        $totalPayable = $this->roundMoney(bcadd($P, $totalInterest, 2));
        $basePayment = $this->roundMoney(bcdiv($totalPayable, (string) $n, 6));
        $rows = [];
        $remaining = $totalPayable;
        $remainingPrincipal = $P;
        $remainingInterest = $totalInterest;

        for ($i = 1; $i <= $n; $i++) {
            $amount = ($i === $n) ? $this->roundMoney($remaining) : $basePayment;
            // Split proportionally by total interest/principal ratio for display.
            $interest = ($i === $n) ? $this->roundMoney($remainingInterest) : $this->roundMoney(bcdiv($totalInterest, (string) $n, 6));
            $principalPart = ($i === $n) ? $this->roundMoney($remainingPrincipal) : $this->roundMoney(bcsub($amount, $interest, 6));
            $remaining = bcsub($remaining, $amount, 6);
            $remainingPrincipal = bcsub($remainingPrincipal, $principalPart, 6);
            $remainingInterest = bcsub($remainingInterest, $interest, 6);
            $balanceAfter = ($i === $n) ? '0.00' : $this->roundMoney(maxDecimal($remainingPrincipal, '0'));
            $rows[] = [
                'number' => $i,
                'due_date' => $this->addPeriod($start, $periodicity, $i)->toDateString(),
                'amount' => $amount,
                'principal' => $principalPart,
                'interest' => $interest,
                'balance_after' => $balanceAfter,
            ];
        }

        $rows = $this->normalizeLastRow($rows, $P);

        return [
            'installment_amount' => $rows[0]['amount'],
            'total_payable' => $totalPayable,
            'total_interest' => $totalInterest,
            'installments' => $rows,
        ];
    }

    private function noInterest(string $P, int $n, CarbonImmutable $start, string $periodicity): array
    {
        $base = $this->roundMoney(bcdiv($P, (string) $n, 6));
        $rows = [];
        $remaining = $P;
        for ($i = 1; $i <= $n; $i++) {
            $principalPart = ($i === $n) ? $this->roundMoney($remaining) : $base;
            $remaining = bcsub($remaining, $principalPart, 6);
            $rows[] = [
                'number' => $i,
                'due_date' => $this->addPeriod($start, $periodicity, $i)->toDateString(),
                'amount' => $principalPart,
                'principal' => $principalPart,
                'interest' => '0.00',
                'balance_after' => ($i === $n) ? '0.00' : $this->roundMoney($remaining),
            ];
        }

        return [
            'installment_amount' => $rows[0]['amount'],
            'total_payable' => $this->roundMoney($P),
            'total_interest' => '0.00',
            'installments' => $rows,
        ];
    }

    private function timeYears(int $n, string $periodicity, string $rateBase): string
    {
        // time in years represented by n periods
        $periodsPerYear = match ($periodicity) {
            'monthly' => '12',
            'biweekly' => '26',
            'weekly' => '52',
            default => throw new InvalidArgumentException('Invalid periodicity'),
        };

        return match ($rateBase) {
            'annual' => bcdiv((string) $n, $periodsPerYear, 12),
            'monthly' => bcdiv((string) $n, '12', 12), // n monthly-rate periods expressed as years equivalent
            default => throw new InvalidArgumentException('Invalid rate base'),
        };
    }

    private function addPeriod(CarbonImmutable $start, string $periodicity, int $n): CarbonImmutable
    {
        return match ($periodicity) {
            'monthly' => $start->addMonthsNoOverflow($n),
            'biweekly' => $start->addDays($n * 14),
            'weekly' => $start->addDays($n * 7),
            default => throw new InvalidArgumentException('Invalid periodicity'),
        };
    }

    private function powDecimal(string $base, int $exp): string
    {
        $result = '1';
        for ($i = 0; $i < $exp; $i++) {
            $result = bcmul($result, $base, 12);
        }

        return $result;
    }

    private function normalizeLastRow(array $rows, string $principal): array
    {
        $sumPrincipal = '0.00';
        foreach ($rows as $row) {
            $sumPrincipal = bcadd($sumPrincipal, $row['principal'], 2);
        }
        $diff = bcsub($principal, $sumPrincipal, 2); // should be added to last principal
        if (bccomp($diff, '0.00', 2) !== 0) {
            $last = count($rows) - 1;
            $rows[$last]['principal'] = $this->roundMoney(bcadd($rows[$last]['principal'], $diff, 2));
            $rows[$last]['amount'] = $this->roundMoney(bcadd($rows[$last]['principal'], $rows[$last]['interest'], 2));
            $rows[$last]['balance_after'] = '0.00';
        }

        return $rows;
    }

    private function dec(string $value): string
    {
        if (! is_numeric($value)) {
            throw new InvalidArgumentException('Invalid decimal: '.$value);
        }

        return $value;
    }

    private function floorMoney(string $value): string
    {
        $sign = str_starts_with($value, '-') ? '-' : '';
        $v = ltrim($value, '+-');
        if (! str_contains($v, '.')) {
            $v .= '.00';
        }
        [$int,$frac] = array_pad(explode('.', $v, 2), 2, '');
        $frac = str_pad($frac, 2, '0');
        $base = $int.'.'.substr($frac, 0, 2);

        return ($sign === '-' && bccomp($base, '0.00', 2) !== 0) ? '-'.$base : $base;
    }

    private function roundMoney(string $value): string
    {
        // HALF_UP to 2 decimals
        $sign = str_starts_with($value, '-') ? '-' : '';
        $v = ltrim($value, '+-');
        if (! str_contains($v, '.')) {
            $v .= '.00';
        }
        [$int, $frac] = array_pad(explode('.', $v, 2), 2, '');
        $frac = str_pad($frac, 3, '0');
        $keep = substr($frac, 0, 2);
        $third = (int) substr($frac, 2, 1);
        $base = $int.'.'.$keep;
        if ($third >= 5) {
            $base = bcadd($base, '0.01', 2);
        }
        if ($sign === '-' && bccomp($base, '0.00', 2) !== 0) {
            return '-'.$base;
        }

        return bccomp($base, '0.00', 2) === 0 ? '0.00' : $base;
    }
}

if (! function_exists('maxDecimal')) {
    function maxDecimal(string $a, string $b): string
    {
        return bccomp($a, $b, 6) >= 0 ? $a : $b;
    }
}
