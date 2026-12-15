<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::create('debt_payments', function (Blueprint $table) {
            $table->id();
            $table->foreignId('user_id')->constrained()->cascadeOnDelete();
            $table->foreignId('debt_id')->nullable()->constrained('debts')->cascadeOnDelete();
            $table->uuid('debt_uuid');
            $table->foreignId('installment_id')->nullable()->constrained('debt_installments')->nullOnDelete();
            $table->uuid('installment_uuid')->nullable();
            $table->uuid('uuid')->unique();
            $table->decimal('amount', 18, 2);
            $table->string('currency', 10);
            $table->decimal('rate_used', 18, 8);
            $table->timestamp('paid_at');
            $table->text('notes')->nullable();
            $table->timestamps();
            $table->softDeletes();

            $table->index(['user_id', 'updated_at']);
            $table->index(['debt_uuid']);
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('debt_payments');
    }
};
