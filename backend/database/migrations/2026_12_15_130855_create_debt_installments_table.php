<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::create('debt_installments', function (Blueprint $table) {
            $table->id();
            $table->foreignId('user_id')->constrained()->cascadeOnDelete();
            $table->foreignId('debt_id')->nullable()->constrained('debts')->cascadeOnDelete();
            $table->uuid('debt_uuid');
            $table->uuid('uuid')->unique();
            $table->unsignedInteger('number');
            $table->date('due_date');
            $table->decimal('amount', 18, 2);
            $table->decimal('principal_component', 18, 2);
            $table->decimal('interest_component', 18, 2);
            $table->decimal('balance_after', 18, 2);
            $table->string('status')->default('pending'); // pending|paid|late
            $table->timestamp('paid_at')->nullable();
            $table->timestamp('late_fee_applied_at')->nullable();
            $table->decimal('late_fee_amount', 18, 2)->default(0);
            $table->timestamps();
            $table->softDeletes();

            $table->index(['user_id', 'updated_at']);
            $table->index(['debt_uuid', 'number']);
            $table->index(['user_id', 'status']);
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('debt_installments');
    }
};
