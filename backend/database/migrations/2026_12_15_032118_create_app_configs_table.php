<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::create('app_configs', function (Blueprint $table) {
            $table->id();
            $table->string('latest_version_name')->nullable();
            $table->unsignedInteger('latest_version_code')->default(0);
            $table->unsignedInteger('min_version_code')->default(0);
            $table->string('release_url')->nullable();
            $table->string('apk_url')->nullable();
            $table->string('apk_sha256')->nullable();
            $table->text('notes')->nullable();
            $table->timestamps();
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('app_configs');
    }
};
