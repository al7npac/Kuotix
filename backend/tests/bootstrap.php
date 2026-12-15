<?php

require __DIR__.'/../vendor/autoload.php';

// Docker Compose provides DB_CONNECTION=pgsql in the environment. PHPUnit's <env force="true">
// updates getenv(), but Laravel's Env repository reads $_ENV/$_SERVER first, so set all three.
$testEnv = [
    'DB_CONNECTION' => 'sqlite',
    'DB_DATABASE' => ':memory:',
    'DB_URL' => '',
];
foreach ($testEnv as $key => $value) {
    $_ENV[$key] = $value;
    $_SERVER[$key] = $value;
    putenv("{$key}={$value}");
}
