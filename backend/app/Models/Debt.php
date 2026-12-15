<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Factories\HasFactory;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use Illuminate\Database\Eloquent\Relations\HasMany;
use Illuminate\Database\Eloquent\SoftDeletes;

class Debt extends Model
{
    use HasFactory, SoftDeletes;

    protected $fillable = [
        'user_id', 'uuid', 'direction', 'person_name', 'principal_amount', 'currency', 'interest_rate_percent', 'rate_base', 'interest_type', 'installments_count', 'periodicity', 'start_date', 'late_fee_percent', 'notes', 'installment_amount', 'total_payable', 'total_interest',
    ];

    protected function casts(): array
    {
        return [
            'principal_amount' => 'decimal:2',
            'interest_rate_percent' => 'decimal:4',
            'late_fee_percent' => 'decimal:4',
            'installment_amount' => 'decimal:2',
            'total_payable' => 'decimal:2',
            'total_interest' => 'decimal:2',
            'start_date' => 'date',
        ];
    }

    public function user(): BelongsTo
    {
        return $this->belongsTo(User::class);
    }

    public function installments(): HasMany
    {
        return $this->hasMany(DebtInstallment::class);
    }

    public function payments(): HasMany
    {
        return $this->hasMany(DebtPayment::class);
    }
}
