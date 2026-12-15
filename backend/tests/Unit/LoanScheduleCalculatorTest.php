<?php

use App\Services\LoanScheduleCalculator;

it('calculates the mandatory french-amortization example', function () {
    $calc = new LoanScheduleCalculator;

    $result = $calc->calculate(
        principal: '2200.00',
        interestRatePercent: '18',
        rateBase: 'annual',
        interestType: 'fixed_balance',
        installmentsCount: 12,
        periodicity: 'monthly',
        startDate: '2026-01-01'
    );

    expect($result['installment_amount'])->toBe('201.69');
    expect($result['total_payable'])->toBe('2420.28');
    expect($result['total_interest'])->toBe('220.28');
    expect($result['installments'])->toHaveCount(12);
    expect($result['installments'][11]['balance_after'])->toBe('0.00');
});
