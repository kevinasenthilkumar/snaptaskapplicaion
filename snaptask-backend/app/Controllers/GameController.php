<?php
declare(strict_types=1);

namespace App\Controllers;

use App\Core\Request;
use App\Core\Response;
use App\Services\GameService;

class GameController
{
    private GameService $service;

    public function __construct()
    {
        $this->service = new GameService();
    }

    public function startSession(Request $request): void
    {
        $gameType = $request->body('game_type', 'CLEANUP');
        $totalItems = (int)$request->body('total_items', 5);

        $session = $this->service->startSession($request->getUserId(), $gameType, $totalItems);
        Response::json($session, 'Game session started successfully');
    }

    public function recordDecision(Request $request): void
    {
        $sessionId = (int)$request->body('session_id');
        $screenshotId = $request->body('screenshot_id') ? (int)$request->body('screenshot_id') : null;
        $localUri = $request->body('local_uri');
        $decision = strtoupper((string)$request->body('decision', 'KEEP'));
        $opStatus = strtoupper((string)$request->body('operation_status', 'SUCCESS'));

        try {
            $result = $this->service->recordCleanupDecision(
                $request->getUserId(),
                $sessionId,
                $screenshotId,
                $localUri,
                $decision,
                $opStatus
            );
            Response::json($result, 'Cleanup decision recorded');
        } catch (\InvalidArgumentException $e) {
            Response::error($e->getMessage(), 404);
        }
    }

    public function completeCleanup(Request $request): void
    {
        $sessionId = (int)$request->body('session_id');
        $clientDate = $request->body('client_date');

        try {
            $result = $this->service->completeCleanupSession($request->getUserId(), $sessionId, $clientDate);
            Response::json($result, 'Cleanup Challenge completed');
        } catch (\InvalidArgumentException $e) {
            Response::error($e->getMessage(), 404);
        }
    }

    public function completePuzzle(Request $request): void
    {
        $sessionId = (int)$request->body('session_id');
        $puzzleType = (string)$request->body('puzzle_type', 'general_knowledge');
        $difficulty = (string)$request->body('difficulty', 'medium');
        $questionCount = (int)$request->body('question_count', 5);
        $correct = (int)$request->body('correct_answers', 0);
        $incorrect = (int)$request->body('incorrect_answers', 0);
        $score = (int)$request->body('score', 0);
        $clientDate = $request->body('client_date');

        try {
            $result = $this->service->completePuzzleSession(
                $request->getUserId(),
                $sessionId,
                $puzzleType,
                $difficulty,
                $questionCount,
                $correct,
                $incorrect,
                $score,
                $clientDate
            );
            Response::json($result, 'Puzzle Challenge completed');
        } catch (\InvalidArgumentException $e) {
            Response::error($e->getMessage(), 404);
        }
    }

    public function getStreak(Request $request): void
    {
        $streak = $this->service->getStreak($request->getUserId());
        Response::json($streak, 'User game streak status');
    }

    public function getHistory(Request $request): void
    {
        $history = $this->service->getHistory($request->getUserId());
        Response::json($history, 'User game history');
    }

    public function getQuestions(Request $request): void
    {
        $puzzleType = (string)(
            $request->query('puzzle_type')
            ?? $request->query('type')
            ?? $request->query('game_type')
            ?? $request->body('puzzle_type')
            ?? $request->body('type')
            ?? $request->body('game_type', 'general_knowledge')
        );
        $difficulty = (string)($request->query('difficulty') ?? $request->body('difficulty', 'medium'));
        $count = (int)($request->query('count') ?? $request->body('count', 5));

        $rawExcluded = $request->body('excluded_ids') ?? $request->query('excluded_ids', []);
        if (is_string($rawExcluded)) {
            $excluded = array_values(array_filter(array_map('trim', explode(',', $rawExcluded))));
        } elseif (is_array($rawExcluded)) {
            $excluded = array_values(array_filter(array_map('strval', $rawExcluded)));
        } else {
            $excluded = [];
        }

        $questions = $this->service->getQuestions(
            $puzzleType,
            $difficulty,
            $count,
            $excluded,
            $request->getUserId()
        );
        Response::json([
            'puzzle_type' => $puzzleType,
            'difficulty' => $difficulty,
            'count' => count($questions),
            'source' => 'mysql',
            'questions' => $questions
        ], 'Puzzle questions retrieved from database');
    }

    public function generatePuzzle(Request $request): void
    {
        $difficulty = (string)($request->query('difficulty') ?? $request->body('difficulty', 'medium'));
        $sessionId = $request->body('session_id') ? (int)$request->body('session_id') : null;
        $preferredType = $request->query('preferred_type') ?? $request->body('preferred_type');

        $excludedIds = $request->body('excluded_puzzle_ids', []);
        $excludedTypes = $request->body('excluded_types', []);

        try {
            $puzzle = $this->service->generatePuzzle(
                $request->getUserId(),
                $difficulty,
                $sessionId,
                is_array($excludedIds) ? $excludedIds : [],
                is_array($excludedTypes) ? $excludedTypes : [],
                is_string($preferredType) ? $preferredType : null
            );
            Response::json($puzzle, 'Visual puzzle retrieved from database');
        } catch (\RuntimeException $e) {
            Response::error($e->getMessage(), 404);
        }
    }

    public function completePuzzleStage(Request $request): void
    {
        $puzzleId = (string)$request->body('puzzle_id');
        $sessionId = $request->body('session_id') ? (int)$request->body('session_id') : null;

        $success = $this->service->completePuzzleStage($request->getUserId(), $puzzleId, $sessionId);
        Response::json(['success' => $success, 'puzzle_id' => $puzzleId], 'Puzzle stage marked completed');
    }
}
