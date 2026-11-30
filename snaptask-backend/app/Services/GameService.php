<?php
declare(strict_types=1);

namespace App\Services;

use App\Repositories\GameRepository;

class GameService
{
    private GameRepository $repo;
    private AiServiceClient $aiClient;

    public function __construct()
    {
        $this->repo = new GameRepository();
        $this->aiClient = new AiServiceClient();
    }

    public function startSession(int $userId, string $gameType, int $totalItems = 5): array
    {
        return $this->repo->createSession($userId, $gameType, $totalItems);
    }

    public function recordCleanupDecision(
        int $userId,
        int $sessionId,
        ?int $screenshotId,
        ?string $localUri,
        string $decision,
        string $opStatus = 'SUCCESS'
    ): array {
        $session = $this->repo->getSessionById($sessionId, $userId);
        if (!$session) {
            throw new \InvalidArgumentException('Game session not found or does not belong to user.');
        }

        $decisionId = $this->repo->recordCleanupDecision($sessionId, $screenshotId, $localUri, $decision, $opStatus);
        $updatedSession = $this->repo->getSessionById($sessionId, $userId);

        return [
            'decision_id' => $decisionId,
            'session' => $updatedSession
        ];
    }

    public function completeCleanupSession(int $userId, int $sessionId, ?string $clientDate = null): array
    {
        $session = $this->repo->getSessionById($sessionId, $userId);
        if (!$session) {
            throw new \InvalidArgumentException('Game session not found or unauthorized.');
        }

        $completedSession = $this->repo->completeCleanupSession($sessionId, $userId);
        $streak = $this->repo->updateStreak($userId, 'CLEANUP', $clientDate);

        return [
            'session' => $completedSession,
            'streak' => $streak
        ];
    }

    public function completePuzzleSession(
        int $userId,
        int $sessionId,
        string $puzzleType,
        string $difficulty,
        int $questionCount,
        int $correctAnswers,
        int $incorrectAnswers,
        int $score,
        ?string $clientDate = null
    ): array {
        $session = $this->repo->getSessionById($sessionId, $userId);
        if (!$session) {
            throw new \InvalidArgumentException('Game session not found or unauthorized.');
        }

        $result = $this->repo->recordPuzzleResult(
            $sessionId,
            $userId,
            $puzzleType,
            $difficulty,
            $questionCount,
            $correctAnswers,
            $incorrectAnswers,
            $score
        );

        $streak = $this->repo->updateStreak($userId, 'PUZZLE', $clientDate);

        return [
            'session' => $result,
            'streak' => $streak
        ];
    }

    public function getStreak(int $userId): array
    {
        $streak = $this->repo->getStreak($userId);
        $days = $this->repo->getStreakDays($userId, 60);

        return [
            'current_streak' => $streak['current_streak'],
            'longest_streak' => $streak['longest_streak'],
            'last_completed_date' => $streak['last_completed_date'],
            'streak_days' => $days
        ];
    }

    public function generatePuzzle(int $userId, ?string $difficulty = 'medium', ?int $sessionId = null): array
    {
        $excludedIds = $this->repo->getRecentPuzzleHistory($userId, 20);
        $excludedTypes = $this->repo->getRecentPuzzleTypes($userId, 2);

        // Try Python AI Microservice first
        $aiRes = $this->aiClient->generatePuzzle($excludedIds, $excludedTypes, $difficulty, $userId);
        if ($aiRes && !empty($aiRes['puzzle_id'])) {
            $this->repo->recordPuzzleGenerated($userId, (string)$aiRes['puzzle_id'], (string)($aiRes['type'] ?? 'jigsaw'), $difficulty ?? 'medium', $sessionId);
            return $aiRes;
        }

        // Fallback local procedural puzzle generator
        $localPuzzle = $this->generateLocalFallbackPuzzle($excludedIds, $excludedTypes, $difficulty ?? 'medium');
        $this->repo->recordPuzzleGenerated($userId, (string)$localPuzzle['puzzle_id'], (string)$localPuzzle['type'], $difficulty ?? 'medium', $sessionId);
        return $localPuzzle;
    }

    public function completePuzzleStage(int $userId, string $puzzleId, ?int $sessionId = null): bool
    {
        return $this->repo->recordPuzzleCompleted($userId, $puzzleId, $sessionId);
    }

    private function generateLocalFallbackPuzzle(array $excludedIds, array $excludedTypes, string $difficulty): array
    {
        $types = ['jigsaw', 'missing_piece', 'odd_one_out', 'guess_object', 'pattern_recognition', 'logical_reasoning', 'image_identification'];
        $availableTypes = array_values(array_diff($types, $excludedTypes));
        $chosenType = !empty($availableTypes) ? $availableTypes[array_rand($availableTypes)] : $types[array_rand($types)];

        $uniqueSuffix = substr(bin2hex(random_bytes(4)), 0, 8);

        switch ($chosenType) {
            case 'jigsaw':
                $shuffles = [[1, 0, 3, 2], [2, 3, 0, 1], [3, 2, 1, 0], [1, 3, 0, 2], [2, 0, 3, 1]];
                $initOrder = $shuffles[array_rand($shuffles)];
                return [
                    'puzzle_id' => "fb_jig_mascot_{$uniqueSuffix}",
                    'type' => 'jigsaw',
                    'title' => 'Mascot Jigsaw Puzzle',
                    'instructions' => 'Tap tiles to swap adjacent quadrants until the SnapTask Mascot is restored.',
                    'images' => ['img_pocket_doll_mascot_small', 'ic_sparkles_accent', 'img_emblem_halo', 'ic_images_emblem'],
                    'options' => [
                        ['id' => '0', 'label' => 'Mascot Head', 'icon' => 'img_pocket_doll_mascot_small', 'symbol' => '🧸', 'color' => '0xFFFFF0F5'],
                        ['id' => '1', 'label' => 'Magic Sparkles', 'icon' => 'ic_sparkles_accent', 'symbol' => '✨', 'color' => '0xFFF0F4FF'],
                        ['id' => '2', 'label' => 'Halo & Shield', 'icon' => 'img_emblem_halo', 'symbol' => '🛡️', 'color' => '0xFFFFFDF0'],
                        ['id' => '3', 'label' => 'Pocket Vault', 'icon' => 'ic_images_emblem', 'symbol' => '🔐', 'color' => '0xFFF3FFF0'],
                    ],
                    'correct_answer' => '0,1,2,3',
                    'difficulty' => $difficulty,
                    'explanation' => 'Great job! The SnapTask mascot and vault emblems are perfectly assembled.',
                    'puzzle_data' => [
                        'theme_name' => 'SnapTask Mascot',
                        'initial_order' => $initOrder,
                        'target_order' => [0, 1, 2, 3],
                        'pieces' => [
                            ['id' => 0, 'label' => 'Mascot Head', 'icon' => 'img_pocket_doll_mascot_small', 'symbol' => '🧸', 'color' => '0xFFFFF0F5'],
                            ['id' => 1, 'label' => 'Magic Sparkles', 'icon' => 'ic_sparkles_accent', 'symbol' => '✨', 'color' => '0xFFF0F4FF'],
                            ['id' => 2, 'label' => 'Halo & Shield', 'icon' => 'img_emblem_halo', 'symbol' => '🛡️', 'color' => '0xFFFFFDF0'],
                            ['id' => 3, 'label' => 'Pocket Vault', 'icon' => 'ic_images_emblem', 'symbol' => '🔐', 'color' => '0xFFF3FFF0'],
                        ]
                    ]
                ];

            case 'odd_one_out':
                $opts = [
                    ['id' => 'bill', 'label' => 'Utility Bill', 'symbol' => '🧾', 'icon' => 'ic_cat_bills'],
                    ['id' => 'receipt', 'label' => 'Store Receipt', 'symbol' => '🛒', 'icon' => 'ic_cat_receipts'],
                    ['id' => 'card', 'label' => 'Payment Card', 'symbol' => '💳', 'icon' => 'ic_cat_shopping'],
                    ['id' => 'game', 'label' => 'Game Controller', 'symbol' => '🎮', 'icon' => 'ic_game_controller'],
                ];
                shuffle($opts);
                return [
                    'puzzle_id' => "fb_odd_finance_{$uniqueSuffix}",
                    'type' => 'odd_one_out',
                    'title' => 'Spot the Odd Picture Out',
                    'instructions' => 'Three of these pictures belong to financial documentation. Which one does NOT belong?',
                    'images' => ['ic_cat_bills', 'ic_cat_receipts', 'ic_cat_shopping', 'ic_game_controller'],
                    'options' => $opts,
                    'correct_answer' => 'game',
                    'difficulty' => $difficulty,
                    'explanation' => 'The Game Controller is an entertainment device; the other three are financial expense documents.',
                    'puzzle_data' => ['theme' => 'Expense & Accounting', 'odd_item_id' => 'game']
                ];

            case 'pattern_recognition':
                $opts = [
                    ['id' => 'opt_hexagon', 'label' => 'Hexagon ⬡ (6 sides)', 'symbol' => '⬡', 'icon' => 'ic_images_emblem'],
                    ['id' => 'opt_circle', 'label' => 'Circle ⭕ (0 sides)', 'symbol' => '⭕', 'icon' => 'img_emblem_halo'],
                    ['id' => 'opt_star', 'label' => 'Octagram ⭐ (8 points)', 'symbol' => '⭐', 'icon' => 'ic_sparkles_accent'],
                    ['id' => 'opt_line', 'label' => 'Segment ➖ (1 line)', 'symbol' => '➖', 'icon' => 'ic_scan_line']
                ];
                shuffle($opts);
                return [
                    'puzzle_id' => "fb_pat_poly_{$uniqueSuffix}",
                    'type' => 'pattern_recognition',
                    'title' => 'Visual Pattern Recognition',
                    'instructions' => 'Inspect the increasing polygon sides: Triangle (3) → Square (4) → Pentagon (5) → ?',
                    'images' => ['ic_images_emblem'],
                    'options' => $opts,
                    'correct_answer' => 'opt_hexagon',
                    'difficulty' => $difficulty,
                    'explanation' => 'The sequence increments vertices by 1: 3 sides, 4 sides, 5 sides → 6 sides (Hexagon).',
                    'puzzle_data' => ['sequence' => ['🔺 Triangle (3)', '🟩 Square (4)', '⬠ Pentagon (5)', '❓ Next Shape']]
                ];

            case 'missing_piece':
                $opts = [
                    ['id' => 'opt_shield', 'label' => 'Shield Core', 'symbol' => '🛡️', 'icon' => 'ic_row_shield_check'],
                    ['id' => 'opt_coffee', 'label' => 'Coffee Cup', 'symbol' => '☕', 'icon' => 'ic_cat_food'],
                    ['id' => 'opt_plane', 'label' => 'Airplane', 'symbol' => '✈️', 'icon' => 'ic_cat_travel'],
                    ['id' => 'opt_music', 'label' => 'Music Note', 'symbol' => '🎵', 'icon' => 'ic_cat_other']
                ];
                shuffle($opts);
                return [
                    'puzzle_id' => "fb_mp_shield_{$uniqueSuffix}",
                    'type' => 'missing_piece',
                    'title' => 'Find the Missing Shield Piece',
                    'instructions' => 'Inspect the 2x2 security emblem. One quadrant is missing. Pick the correct piece.',
                    'images' => ['ic_row_shield_check'],
                    'options' => $opts,
                    'correct_answer' => 'opt_shield',
                    'difficulty' => $difficulty,
                    'explanation' => 'The emblem is a security shield matrix: star, key, lock and shield core complete the vault.',
                    'puzzle_data' => ['scene_name' => 'Security Vault Crest', 'missing_position' => 'Bottom-Right', 'clue' => 'Top: [Gold Star 🌟, Silver Key 🗝️] | Bottom: [Bronze Lock 🔒, ???]']
                ];

            case 'guess_object':
                $opts = [
                    ['id' => 'opt_camera', 'label' => 'DSLR Camera Lens', 'symbol' => '📷', 'icon' => 'ic_images_emblem'],
                    ['id' => 'opt_telescope', 'label' => 'Deep Space Telescope', 'symbol' => '🔭', 'icon' => 'ic_cat_study'],
                    ['id' => 'opt_microscope', 'label' => 'Lab Microscope', 'symbol' => '🔬', 'icon' => 'ic_cat_other'],
                    ['id' => 'opt_flashlight', 'label' => 'LED Flashlight', 'symbol' => '🔦', 'icon' => 'ic_sparkles_accent']
                ];
                shuffle($opts);
                return [
                    'puzzle_id' => "fb_go_cam_{$uniqueSuffix}",
                    'type' => 'guess_object',
                    'title' => 'Guess the Object',
                    'instructions' => 'Read the visual clue and identify the optical equipment shown in the silhouette.',
                    'images' => ['ic_images_emblem'],
                    'options' => $opts,
                    'correct_answer' => 'opt_camera',
                    'difficulty' => $difficulty,
                    'explanation' => 'The aperture blades and shutter curtain identify a professional photographic camera lens.',
                    'puzzle_data' => ['clue' => 'Optical diaphragm with aperture blades: Captures light photons and saves memory snapshots.', 'symbol' => '📷', 'icon' => 'ic_images_emblem']
                ];

            case 'logical_reasoning':
                $opts = [
                    ['id' => 'opt_6', 'label' => '6 Pearls ⚪', 'symbol' => '6️⃣', 'icon' => 'ic_sparkles_accent'],
                    ['id' => 'opt_5', 'label' => '5 Pearls ⚪', 'symbol' => '5️⃣', 'icon' => 'ic_cat_study'],
                    ['id' => 'opt_8', 'label' => '8 Pearls ⚪', 'symbol' => '8️⃣', 'icon' => 'ic_cat_study'],
                    ['id' => 'opt_4', 'label' => '4 Pearls ⚪', 'symbol' => '4️⃣', 'icon' => 'ic_cat_study']
                ];
                shuffle($opts);
                return [
                    'puzzle_id' => "fb_log_balance_{$uniqueSuffix}",
                    'type' => 'logical_reasoning',
                    'title' => 'Picture Logic Challenge',
                    'instructions' => 'Scale 1: 1 Diamond 💎 balances 2 Rubies 🔴. Scale 2: 1 Ruby 🔴 balances 3 Pearls ⚪. How many Pearls ⚪ balance 1 Diamond 💎?',
                    'images' => [],
                    'options' => $opts,
                    'correct_answer' => 'opt_6',
                    'difficulty' => $difficulty,
                    'explanation' => 'Substitution logic: 1 💎 = 2 🔴 = 2 × (3 ⚪) = 6 ⚪.',
                    'puzzle_data' => ['diagram' => '💎 = 🔴 + 🔴  |  🔴 = ⚪ + ⚪ + ⚪  |  💎 = ??? ⚪']
                ];

            default: // image_identification
                $opts = [
                    ['id' => 'opt_boarding_pass', 'label' => 'Airline Boarding Pass', 'symbol' => '🎫', 'icon' => 'ic_cat_tickets'],
                    ['id' => 'opt_receipt', 'label' => 'Grocery Supermarket Receipt', 'symbol' => '🧾', 'icon' => 'ic_cat_receipts'],
                    ['id' => 'opt_medical', 'label' => 'Pharmacy Medical Script', 'symbol' => '💊', 'icon' => 'ic_cat_other'],
                    ['id' => 'opt_license', 'label' => 'State Driver License', 'symbol' => '🪪', 'icon' => 'ic_lock']
                ];
                shuffle($opts);
                return [
                    'puzzle_id' => "fb_img_id_pass_{$uniqueSuffix}",
                    'type' => 'image_identification',
                    'title' => 'Image Identification',
                    'instructions' => 'Inspect the visual credential icon. Which document category does it identify?',
                    'images' => ['ic_cat_tickets'],
                    'options' => $opts,
                    'correct_answer' => 'opt_boarding_pass',
                    'difficulty' => $difficulty,
                    'explanation' => 'Gate codes, seat allocations and airline barcodes signify a flight boarding pass.',
                    'puzzle_data' => ['featured_icon' => 'ic_cat_tickets', 'featured_symbol' => '🎫', 'clue' => 'Barcode stub, gate number B14, boarding group 2, seat 12A.']
                ];
        }
    }

    public function getHistory(int $userId): array
    {
        return $this->repo->getHistory($userId, 30);
    }

    public function getQuestions(string $puzzleType, string $difficulty = 'medium', int $count = 5, array $excludedIds = []): array
    {
        // Try Python AI Microservice first
        $aiRes = $this->aiClient->generateGameQuestions($puzzleType, $difficulty, $count, $excludedIds);
        if ($aiRes && !empty($aiRes['questions'])) {
            return $aiRes['questions'];
        }

        // Fallback question bank if Python microservice is offline
        return $this->getFallbackQuestions($puzzleType, $difficulty, $count);
    }

    private function getFallbackQuestions(string $puzzleType, string $difficulty, int $count): array
    {
        $all = [
            [
                'id' => 'fb_01',
                'question' => 'What comes next in this sequence: 2, 4, 8, 16, ?',
                'options' => ['20', '24', '32', '36'],
                'correct_answer' => '32',
                'explanation' => 'Each number is multiplied by 2.',
                'difficulty' => $difficulty,
                'type' => $puzzleType
            ],
            [
                'id' => 'fb_02',
                'question' => 'Which planet is known as the Red Planet?',
                'options' => ['Venus', 'Mars', 'Jupiter', 'Saturn'],
                'correct_answer' => 'Mars',
                'explanation' => 'Mars appears reddish due to iron oxide on its surface.',
                'difficulty' => $difficulty,
                'type' => $puzzleType
            ],
            [
                'id' => 'fb_03',
                'question' => 'What has keys but no locks, and space but no rooms?',
                'options' => ['A Map', 'A Keyboard', 'A Chest', 'A Door'],
                'correct_answer' => 'A Keyboard',
                'explanation' => 'A computer keyboard has keys and a space bar.',
                'difficulty' => $difficulty,
                'type' => $puzzleType
            ],
            [
                'id' => 'fb_04',
                'question' => 'If all roses are flowers and some flowers fade quickly, what is certainly true?',
                'options' => ['All roses fade quickly', 'Some flowers are roses', 'No roses fade', 'All flowers are roses'],
                'correct_answer' => 'Some flowers are roses',
                'explanation' => 'Since all roses are flowers, members of the rose set are flowers.',
                'difficulty' => $difficulty,
                'type' => $puzzleType
            ],
            [
                'id' => 'fb_05',
                'question' => 'What is the next number in Fibonacci series: 1, 1, 2, 3, 5, 8, ?',
                'options' => ['11', '12', '13', '15'],
                'correct_answer' => '13',
                'explanation' => '5 + 8 = 13.',
                'difficulty' => $difficulty,
                'type' => $puzzleType
            ]
        ];

        return array_slice($all, 0, $count);
    }
}
