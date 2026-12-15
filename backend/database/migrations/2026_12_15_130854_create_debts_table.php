<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::create('debts', function (Blueprint $table) {
            $table->id();
            $table->foreignId('user_id')->constrained()->cascadeOnDelete();
            $table->uuid('uuid')->unique();
            $table->string('direction'); // owed_by_me | owed_to_me
            $table->string('person_name');
            $table->decimal('principal_amount', 18, 2);
            $table->string('currency', 10);
            $table->decimal('interest_rate_percent', 8, 4)->default(0);
            $table->string('rate_base')->default('annual'); // annual|monthly
            $table->string('interest_type')->default('fixed_balance'); // fixed_balance|simple|none
            $table->unsignedInteger('installments_count');
            $table->string('periodicity'); // monthly|biweekly|weekly
            $table->date('start_date');
            $table->decimal('late_fee_percent', 8, 4)->default(0);
            $table->text('notes')->nullable();
            $table->decimal('installment_amount', 18, 2)->default(0);
            $table->decimal('total_payable', 18, 2)->default(0);
            $table->decimal('total_interest', 18, 2)->default(0);
            $table->timestamps();
            $table->softDeletes();

            $table->index(['user_id', 'updated_at']);
            $table->index(['user_id', 'direction']);
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('debts');
    }
};
