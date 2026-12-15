<?php

namespace App\Http\Middleware;

use Closure;
use Illuminate\Http\Request;
use Symfony\Component\HttpFoundation\Response;

class EnsureUserIsOwner
{
    public function handle(Request $request, Closure $next): Response
    {
        $user = $request->user();
        if (! $user || $user->role !== 'owner') {
            return response()->json([
                'message' => 'Forbidden.',
                'code' => 'forbidden',
            ], 403);
        }

        return $next($request);
    }
}
