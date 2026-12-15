<?php

use App\Http\Middleware\EnsureDeviceHeaderIsAllowed;
use App\Http\Middleware\EnsureDeviceIsActive;
use App\Http\Middleware\EnsureUserIsOwner;
use Illuminate\Auth\Access\AuthorizationException;
use Illuminate\Auth\AuthenticationException;
use Illuminate\Database\Eloquent\ModelNotFoundException;
use Illuminate\Foundation\Application;
use Illuminate\Foundation\Configuration\Exceptions;
use Illuminate\Foundation\Configuration\Middleware;
use Illuminate\Http\Request;
use Illuminate\Validation\ValidationException;
use Symfony\Component\HttpKernel\Exception\HttpExceptionInterface;
use Symfony\Component\HttpKernel\Exception\NotFoundHttpException;

return Application::configure(basePath: dirname(__DIR__))
    ->withRouting(
        web: __DIR__.'/../routes/web.php',
        api: __DIR__.'/../routes/api.php',
        commands: __DIR__.'/../routes/console.php',
        health: '/up',
    )
    ->withMiddleware(function (Middleware $middleware): void {
        $middleware->redirectGuestsTo(fn () => null);
        $middleware->alias([
            'device.header' => EnsureDeviceHeaderIsAllowed::class,
            'device.active' => EnsureDeviceIsActive::class,
            'role.owner' => EnsureUserIsOwner::class,
        ]);
    })
    ->withExceptions(function (Exceptions $exceptions): void {
        $exceptions->shouldRenderJsonWhen(
            fn (Request $request) => $request->is('api/*') || $request->expectsJson(),
        );

        $exceptions->render(function (Throwable $e, Request $request) {
            if (! $request->is('api/*') && ! $request->expectsJson()) {
                return null;
            }

            if ($e instanceof ValidationException) {
                return response()->json([
                    'message' => 'The given data was invalid.',
                    'code' => 'validation_error',
                    'errors' => $e->errors(),
                ], 422);
            }

            if ($e instanceof AuthenticationException) {
                return response()->json([
                    'message' => 'Unauthenticated.',
                    'code' => 'unauthenticated',
                ], 401);
            }

            if ($e instanceof AuthorizationException) {
                return response()->json([
                    'message' => 'Forbidden.',
                    'code' => 'forbidden',
                ], 403);
            }

            if ($e instanceof NotFoundHttpException) {
                return response()->json([
                    'message' => 'Not found.',
                    'code' => 'not_found',
                ], 404);
            }

            if ($e instanceof ModelNotFoundException) {
                return response()->json([
                    'message' => 'Not found.',
                    'code' => 'not_found',
                ], 404);
            }

            if ($e instanceof HttpExceptionInterface) {
                $status = $e->getStatusCode();
                $code = match ($status) {
                    401 => 'unauthenticated',
                    403 => 'forbidden',
                    404 => 'not_found',
                    429 => 'too_many_requests',
                    default => 'http_error',
                };

                return response()->json([
                    'message' => $e->getMessage() ?: 'Request error.',
                    'code' => $code,
                ], $status);
            }

            return null;
        });
    })->create();
