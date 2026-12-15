<?php

namespace App\Console\Commands;

use Illuminate\Console\Command;

class RemindInstallments extends Command
{
    protected $signature = 'installments:remind';

    protected $description = 'Send installment reminders (Phase 4 placeholder)';

    public function handle(): int
    {
        $this->info('installments:remind: no installment table yet (Phase 4).');

        return self::SUCCESS;
    }
}
