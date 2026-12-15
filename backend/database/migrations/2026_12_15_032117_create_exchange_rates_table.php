<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::create('exchange_rates', function (Blueprint $table) {
            $table->id();
            $table->string('currency', 10);
            $table->string('source', 50);
            $table->string('name')->nullable();
            $table->decimal('buy', 18, 8)->nullable();
            $table->decimal('sell', 18, 8)->nullable();
            $table->decimal('average', 18, 8);
            $table->timestamp('source_updated_at')->nullable();
            $table->timestamp('fetched_at');
            $table->timestamps();

            $table->index(['currency', 'source']);
            $table->index('fetched_at');
            $table->index('source_updated_at');
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('exchange_rates');
    }
};
