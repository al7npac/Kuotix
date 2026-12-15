<?php

namespace App\Console\Commands;

use Illuminate\Console\Command;

class MarkLateInstallments extends Command
{
    protected $signature = 'installments:mark-late';

    protected $description = 'Mark overdue installments as late (Phase 4 placeholder)';

    public function handle(): int
    {
        $this->info('installments:mark-late: no installment table yet (Phase 4).');

        return self::SUCCESS;
    }
}
