<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Factories\HasFactory;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use Illuminate\Database\Eloquent\SoftDeletes;

class DebtInstallment extends Model
{
    use HasFactory, SoftDeletes;

    protected $fillable = [
        'user_id', 'debt_id', 'debt_uuid', 'uuid', 'number', 'due_date', 'amount', 'principal_component', 'interest_component', 'balance_after', 'status', 'paid_at', 'late_fee_applied_at', 'late_fee_amount',
    ];

    protected function casts(): array
    {
        return [
            'due_date' => 'date',
            'amount' => 'decimal:2',
            'principal_component' => 'decimal:2',
            'interest_component' => 'decimal:2',
            'balance_after' => 'decimal:2',
            'late_fee_amount' => 'decimal:2',
            'paid_at' => 'datetime',
            'late_fee_applied_at' => 'datetime',
        ];
    }

    public function debt(): BelongsTo
    {
        return $this->belongsTo(Debt::class);
    }

    public function user(): BelongsTo
    {
        return $this->belongsTo(User::class);
    }
}
