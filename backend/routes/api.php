<?php

use App\Http\Controllers\Api\Admin\DeviceAdminController;
use App\Http\Controllers\Api\AppVersionController;
use App\Http\Controllers\Api\AuthController;
use App\Http\Controllers\Api\DebtController;
use App\Http\Controllers\Api\DeviceController;
use App\Http\Controllers\Api\RateController;
use App\Http\Controllers\Api\ReleaseWebhookController;
use App\Http\Controllers\Api\SyncController;
use Illuminate\Support\Facades\Route;

Route::post('/auth/register', [AuthController::class, 'register'])->middleware('throttle:login');
Route::post('/auth/login', [AuthController::class, 'login'])->middleware('throttle:login');

Route::get('/app/version', [AppVersionController::class, 'show'])->middleware('throttle:api');
Route::post('/webhooks/release', [ReleaseWebhookController::class, 'store'])->middleware('throttle:api');

Route::middleware(['device.header', 'auth:sanctum', 'device.active', 'throttle:api'])->group(function () {
    Route::post('/auth/logout', [AuthController::class, 'logout']);

    Route::get('/rates', [RateController::class, 'index']);

    Route::post('/devices/register', [DeviceController::class, 'register']);
    Route::post('/devices/heartbeat', [DeviceController::class, 'heartbeat']);

    Route::post('/sync/push', [SyncController::class, 'push']);
    Route::get('/sync/pull', [SyncController::class, 'pull']);

    Route::get('/debts', [DebtController::class, 'index']);
    Route::post('/debts', [DebtController::class, 'store']);
    Route::get('/debts/{uuid}', [DebtController::class, 'show']);
    Route::post('/debts/{uuid}/installments/{installmentUuid}/pay', [DebtController::class, 'payInstallment']);

    Route::middleware('role.owner')->prefix('admin')->group(function () {
        Route::get('/users', [DeviceAdminController::class, 'users']);
        Route::get('/users/{user}/devices', [DeviceAdminController::class, 'devicesByUser']);
        Route::get('/devices', [DeviceAdminController::class, 'index']);
        Route::get('/stats', [DeviceAdminController::class, 'stats']);
        Route::post('/devices/{device:device_uuid}/approve', [DeviceAdminController::class, 'approve']);
        Route::post('/devices/{device:device_uuid}/block', [DeviceAdminController::class, 'block']);
        Route::post('/devices/{device:device_uuid}/unblock', [DeviceAdminController::class, 'unblock']);
    });
});
