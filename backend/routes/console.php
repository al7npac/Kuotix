<?php

use Illuminate\Foundation\Inspiring;
use Illuminate\Support\Facades\Artisan;
use Illuminate\Support\Facades\Schedule;

Artisan::command('inspire', function () {
    $this->comment(Inspiring::quote());
})->purpose('Display an inspiring quote');

Schedule::command('rates:fetch')->everyThirtyMinutes();
Schedule::command('installments:mark-late')->daily()->withoutOverlapping();
Schedule::command('installments:remind')->daily()->withoutOverlapping();
