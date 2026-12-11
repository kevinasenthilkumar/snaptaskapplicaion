<?php
declare(strict_types=1);

namespace App\Services;

use App\Repositories\GameRepository;

class GameService
{
    private GameRepository $repo;

    public function __construct()
    {
        $this->repo = new GameRepository();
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
            'session' => $updatedSession,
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
            'streak' => $streak,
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
            'streak' => $streak,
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
            'streak_days' => $days,
        ];
    }

    public function generatePuzzle(
        int $userId,
        ?string $difficulty = 'medium',
        ?int $sessionId = null,
        array $clientExcludedIds = [],
        array $clientExcludedTypes = [],
        ?string $preferredType = null
    ): array {
        $recentIds = $this->repo->getRecentPuzzleHistory($userId, 40);
        $recentTypes = $this->repo->getRecentPuzzleTypes($userId, 2);

        $excludedIds = array_values(array_unique(array_merge($recentIds, $clientExcludedIds)));
        $excludedTypes = ($preferredType !== null && $preferredType !== '')
            ? []
            : array_values(array_unique(array_merge($recentTypes, $clientExcludedTypes)));

        $normDiff = $this->normalizeDifficulty($difficulty);
        $normPref = $preferredType ? $this->normalizeGameType($preferredType) : null;

        $row = $this->repo->fetchRandomVisualPuzzle($normPref, $normDiff, $excludedIds, $excludedTypes);
        if (!$row && $normDiff !== 'all') {
            $row = $this->repo->fetchRandomVisualPuzzle($normPref, 'all', $excludedIds, $excludedTypes);
        }
        if (!$row) {
            throw new \RuntimeException('No active visual puzzles found in the database for the requested filter.');
        }

        $puzzle = $this->mapDbRowToGeneratedPuzzle($row);
        $this->repo->recordPuzzleGenerated(
            $userId,
            $puzzle['puzzle_id'],
            $puzzle['type'],
            $puzzle['difficulty'],
            $sessionId
        );

        return $puzzle;
    }

    public function completePuzzleStage(int $userId, string $puzzleId, ?int $sessionId = null): bool
    {
        return $this->repo->recordPuzzleCompleted($userId, $puzzleId, $sessionId);
    }

    public function getHistory(int $userId): array
    {
        return $this->repo->getHistory($userId, 30);
    }

    public function getQuestions(
        string $puzzleType,
        string $difficulty = 'medium',
        int $count = 5,
        array $clientExcludedIds = [],
        ?int $userId = null
    ): array {
        $normType = $this->normalizeGameType($puzzleType);
        $normDiff = $this->normalizeDifficulty($difficulty);
        $safeCount = max(1, min(50, $count));

        $recentIds = ($userId && $userId > 0)
            ? $this->repo->getRecentPuzzleHistory($userId, 60)
            : [];
        $excludedKeys = array_values(array_unique(array_merge($recentIds, $clientExcludedIds)));

        $rows = $this->repo->fetchQuestions($normType, $normDiff, $safeCount, $excludedKeys, true);
        if (empty($rows)) {
            return [];
        }

        $questions = [];
        foreach ($rows as $row) {
            $mapped = $this->mapDbRowToQuestionDto($row);
            $questions[] = $mapped;

            if ($userId && $userId > 0) {
                $this->repo->recordPuzzleGenerated(
                    $userId,
                    $mapped['id'],
                    $mapped['type'],
                    $mapped['difficulty'],
                    null
                );
            }
        }

        return $questions;
    }

    private function normalizeGameType(string $raw): string
    {
        $key = strtolower(trim($raw));
        return match ($key) {
            'ai_generated', 'ai', 'ai_questions', 'ai_related' => 'ai_related',
            'picture', 'picture_puzzle', 'picture_puzzles' => 'picture_puzzles',
            'gk', 'general', 'general_knowledge' => 'general_knowledge',
            'logic', 'logical', 'logical_reasoning' => 'logical_reasoning',
            'riddle', 'riddles' => 'riddles',
            'pattern', 'patterns', 'pattern_recognition' => 'pattern_recognition',
            'odd', 'odd_one_out' => 'odd_one_out',
            'missing', 'missing_piece' => 'missing_piece',
            'guess', 'guess_object', 'guess_the_object' => 'guess_object',
            'image_id', 'image_identification' => 'image_identification',
            'jigsaw' => 'jigsaw',
            'all', '' => 'all',
            default => $key,
        };
    }

    private function normalizeDifficulty(?string $raw): string
    {
        $key = strtolower(trim((string)$raw));
        return match ($key) {
            'easy', 'medium', 'hard' => $key,
            'all', 'any', '' => 'all',
            default => 'medium',
        };
    }

    private function resolvePublicImageUrl(?string $imageRef): ?string
    {
        if (!$imageRef) {
            return null;
        }
        if (str_starts_with($imageRef, 'http://') || str_starts_with($imageRef, 'https://')) {
            return $imageRef;
        }
        $host = $_SERVER['HTTP_HOST'] ?? '';
        if ($host !== '') {
            $scheme = (!empty($_SERVER['HTTPS']) && $_SERVER['HTTPS'] !== 'off') ? 'https' : 'http';
            $base = "{$scheme}://{$host}";
        } else {
            $base = rtrim((string)(getenv('APP_URL') ?: 'http://localhost:8000'), '/');
        }
        return $base . '/' . ltrim($imageRef, '/');
    }

    private function mapDbRowToQuestionDto(array $row): array
    {
        $rawOptions = json_decode((string)$row['options_json'], true);
        if (!is_array($rawOptions)) {
            $rawOptions = [];
        }
        $visualConfig = !empty($row['visual_config_json'])
            ? json_decode((string)$row['visual_config_json'], true)
            : null;

        $optionStrings = [];
        $correctAnswer = (string)$row['correct_answer'];

        // Convert structured visual options ({id, label, symbol}) cleanly for quiz screen display
        foreach ($rawOptions as $opt) {
            if (is_array($opt)) {
                $label = (string)($opt['label'] ?? $opt['id'] ?? '');
                $symbol = isset($opt['symbol']) && $opt['symbol'] !== '' ? (string)$opt['symbol'] . ' ' : '';
                $display = trim($symbol . $label);
                $optionStrings[] = $display;
                if (isset($opt['id']) && (string)$opt['id'] === $correctAnswer) {
                    $correctAnswer = $display;
                }
            } else {
                $optionStrings[] = (string)$opt;
            }
        }

        $questionText = (string)$row['description'];
        $visualHint = null;
        if (is_array($visualConfig)) {
            if (!empty($visualConfig['visual_hint'])) {
                $visualHint = (string)$visualConfig['visual_hint'];
            } elseif (!empty($visualConfig['clue'])) {
                $clue = (string)$visualConfig['clue'];
                $visualHint = $clue;
                if (str_starts_with($questionText, 'Inspect ') || str_starts_with($questionText, 'Read the visual')) {
                    $questionText = (string)$row['title'] . ': ' . $questionText;
                }
            } elseif (!empty($visualConfig['sequence']) && is_array($visualConfig['sequence'])) {
                $visualHint = implode(' ', array_map('strval', $visualConfig['sequence']));
            }
        }

        $imageRef = !empty($row['image_ref']) ? (string)$row['image_ref'] : null;

        return [
            'id' => (string)$row['external_key'],
            'external_key' => (string)$row['external_key'],
            'title' => (string)$row['title'],
            'question' => $questionText,
            'options' => $optionStrings,
            'correct_answer' => $correctAnswer,
            'explanation' => (string)$row['explanation'],
            'difficulty' => (string)$row['difficulty'],
            'type' => (string)$row['game_type'],
            'visual_subtype' => $row['visual_subtype'] ? (string)$row['visual_subtype'] : null,
            'visual_hint' => $visualHint,
            'image_ref' => $imageRef,
            'image_url' => $this->resolvePublicImageUrl($imageRef),
            'visual_config' => $visualConfig,
        ];
    }

    private function mapDbRowToGeneratedPuzzle(array $row): array
    {
        $rawOptions = json_decode((string)$row['options_json'], true);
        if (!is_array($rawOptions)) {
            $rawOptions = [];
        }
        $visualConfig = !empty($row['visual_config_json'])
            ? json_decode((string)$row['visual_config_json'], true)
            : [];
        if (!is_array($visualConfig)) {
            $visualConfig = [];
        }

        $structuredOptions = [];
        $images = [];
        foreach ($rawOptions as $idx => $opt) {
            if (is_array($opt)) {
                $icon = $opt['icon'] ?? 'ic_images_emblem';
                $structuredOptions[] = [
                    'id' => (string)($opt['id'] ?? $idx),
                    'label' => (string)($opt['label'] ?? ''),
                    'icon' => $icon,
                    'symbol' => $opt['symbol'] ?? null,
                    'color' => $opt['color'] ?? null,
                ];
                if ($icon) {
                    $images[] = $icon;
                }
            } else {
                $val = (string)$opt;
                $structuredOptions[] = [
                    'id' => $val,
                    'label' => $val,
                    'icon' => 'ic_sparkles_accent',
                    'symbol' => null,
                    'color' => null,
                ];
            }
        }

        $subtype = $row['visual_subtype'] ? (string)$row['visual_subtype'] : (string)$row['game_type'];
        if ($subtype === 'diagram') {
            $subtype = 'pattern_recognition';
            if (empty($visualConfig['sequence']) && !empty($visualConfig['visual_hint'])) {
                $visualConfig['sequence'] = [(string)$visualConfig['visual_hint']];
            }
        }

        $imageRef = !empty($row['image_ref']) ? (string)$row['image_ref'] : null;

        return [
            'puzzle_id' => (string)$row['external_key'],
            'type' => $subtype,
            'game_type' => (string)$row['game_type'],
            'source' => 'mysql',
            'title' => (string)$row['title'],
            'instructions' => (string)$row['description'],
            'images' => array_values(array_unique($images)),
            'image_ref' => $imageRef,
            'image_url' => $this->resolvePublicImageUrl($imageRef),
            'options' => $structuredOptions,
            'correct_answer' => (string)$row['correct_answer'],
            'difficulty' => (string)$row['difficulty'],
            'explanation' => (string)$row['explanation'],
            'puzzle_data' => $visualConfig,
        ];
    }
}
