<?php

return [
    'device_limit' => (int) env('DEVICE_LIMIT_DEFAULT', 3),
    'rates_url' => env('RATES_FETCH_URL', 'https://ve.dolarapi.com/v1/cotizaciones'),
];
