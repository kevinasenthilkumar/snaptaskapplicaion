<?php
declare(strict_types=1);

namespace App\Services;

use App\Core\Logger;
use App\Helpers\FileUpload;
use App\Helpers\HashHelper;
use App\Models\Screenshot;
use App\Repositories\NotificationRepository;
use App\Repositories\ScreenshotRepository;
use App\Repositories\TrashRepository;

class ScreenshotService
{
    private ScreenshotRepository $screenshotRepo;
    private NotificationRepository $notificationRepo;
    private AiServiceClient $aiClient;

    public function __construct()
    {
        $this->screenshotRepo = new ScreenshotRepository();
        $this->notificationRepo = new NotificationRepository();
        $this->aiClient = new AiServiceClient();
    }

    public function upload(int $userId, array $file, ?string $localMediaId = null, ?string $capturedAt = null): Screenshot
    {
        $stored = FileUpload::save($file);
        $perceptualHash = HashHelper::computePerceptualHash($stored['absolute_path']);

        // Check exact duplicate by hash
        $existing = $this->screenshotRepo->findByHash($stored['file_hash'], $userId);
        if ($existing) {
            Logger::info("User {$userId} re-uploaded existing screenshot ID {$existing->id}");
            return $existing;
        }

        $screenshot = $this->screenshotRepo->create([
            'user_id' => $userId,
            'local_media_id' => $localMediaId,
            'file_path' => $stored['file_path'],
            'file_name' => $stored['file_name'],
            'file_hash' => $stored['file_hash'],
            'perceptual_hash' => $perceptualHash,
            'mime_type' => $stored['mime_type'],
            'file_size' => $stored['file_size'],
            'width' => $stored['width'],
            'height' => $stored['height'],
            'category' => 'Other',
            'status' => 'pending',
            'captured_at' => $capturedAt ?: date('Y-m-d H:i:s'),
        ]);

        // Immediate AI pipeline analysis upon upload
        try {
            return $this->analyze($screenshot->id, $userId);
        } catch (\Throwable $e) {
            Logger::warning("Immediate AI analysis failed for screenshot {$screenshot->id}", [
                'exception' => get_class($e),
            ]);
            return $this->screenshotRepo->findById($screenshot->id, $userId) ?: $screenshot;
        }
    }

    public function analyze(int $screenshotId, int $userId): Screenshot
    {
        $screenshot = $this->screenshotRepo->findById($screenshotId, $userId);
        if (!$screenshot) {
            throw new \InvalidArgumentException('Screenshot not found.');
        }

        $fullPath = dirname(__DIR__, 2) . '/storage/' . ltrim($screenshot->file_path, '/');
        if (!file_exists($fullPath)) {
            throw new \RuntimeException('Screenshot physical file missing from storage.');
        }

        // Call Python AI Microservice Full Pipeline
        $aiResult = $this->aiClient->analyzeScreenshot($fullPath);

        if (!$aiResult || empty($aiResult['success'])) {
            // Fallback: simple heuristic update if AI service is temporarily unavailable
            $updateData = [
                'status' => 'classified',
                'category' => 'Other',
                'confidence' => 0.50,
                'extracted_title' => pathinfo($screenshot->file_name, PATHINFO_FILENAME),
            ];
            $this->screenshotRepo->update($screenshotId, $userId, $updateData);
            return $this->screenshotRepo->findById($screenshotId, $userId);
        }

        $data = $aiResult['data'] ?? [];
        $category = $data['category'] ?? 'Other';
        $confidence = (float)($data['confidence'] ?? ($data['classification_confidence'] ?? 0.85));
        $alternatives = $data['alternatives'] ?? [];
        $ocrText = $data['ocr_text'] ?? '';
        $title = !empty($data['extracted_title']) ? $data['extracted_title'] : 'Screenshot ' . date('M d');
        $desc = $data['summary'] ?? ($data['extracted_description'] ?? null);
        $extractedDate = $data['extracted_date'] ?? null;
        $extractedTime = $data['extracted_time'] ?? null;
        $location = $data['extracted_location'] ?? null;
        $amount = isset($data['extracted_amount']) ? (float)$data['extracted_amount'] : null;
        $currency = $data['extracted_currency'] ?? 'INR';
        $extractedMeta = $data['extracted_metadata'] ?? [];
        $summary = $data['summary'] ?? null;
        $isSensitive = !empty($data['is_sensitive']) ? 1 : 0;
        $sensitiveTypes = $data['sensitive_types'] ?? [];
        $perceptualHash = $data['perceptual_hash'] ?? $screenshot->perceptual_hash;

        $updateData = [
            'category' => $category,
            'classification_confidence' => $confidence,
            'confidence' => $confidence,
            'alternatives_json' => $alternatives,
            'ocr_text' => $ocrText,
            'extracted_title' => $title,
            'extracted_description' => $desc,
            'extracted_date' => $extractedDate,
            'extracted_time' => $extractedTime,
            'extracted_location' => $location,
            'extracted_amount' => $amount,
            'extracted_currency' => $currency,
            'extracted_metadata_json' => $extractedMeta,
            'summary' => $summary,
            'is_sensitive' => $isSensitive,
            'sensitive_types_json' => $sensitiveTypes,
            'perceptual_hash' => $perceptualHash,
            'status' => 'classified',
            'ai_metadata' => $data['ai_metadata'] ?? [],
        ];

        $this->screenshotRepo->update($screenshotId, $userId, $updateData);

        // Save dense vector embedding for semantic search
        if (!empty($data['vector_embedding']) && is_array($data['vector_embedding'])) {
            $this->screenshotRepo->saveEmbedding($userId, $screenshotId, $data['vector_embedding']);
        }

        // Send inbox notification
        $this->notificationRepo->create([
            'user_id' => $userId,
            'type' => 'screenshot_classified',
            'title' => "Categorized as {$category}",
            'body' => "\"{$title}\" analyzed and filed into {$category}.",
            'data' => ['screenshot_id' => $screenshotId, 'category' => $category],
        ]);

        return $this->screenshotRepo->findById($screenshotId, $userId);
    }

    public function searchSemantic(string $query, int $userId): array
    {
        $candidates = $this->screenshotRepo->getActiveForSemanticSearch($userId);
        if (empty($candidates)) {
            return [];
        }

        $res = $this->aiClient->semanticSearch($query, $candidates);
        if (!$res || empty($res['data']['results'])) {
            // Fallback to keyword search
            return array_map(fn($s) => $s->toArray(), $this->screenshotRepo->search($userId, $query));
        }

        $rankedIds = array_column($res['data']['results'], 'id');
        $scoresById = array_column($res['data']['results'], 'similarity_score', 'id');

        $resultList = [];
        foreach ($rankedIds as $id) {
            $s = $this->screenshotRepo->findById((int)$id, $userId);
            if ($s) {
                $arr = $s->toArray();
                $arr['similarity_score'] = $scoresById[$id] ?? 0.0;
                $resultList[] = $arr;
            }
        }
        return $resultList;
    }

    public function getDuplicates(int $userId): array
    {
        $items = $this->screenshotRepo->getAllActiveForDuplicates($userId);
        if (empty($items)) {
            return ['exact_duplicate_groups' => [], 'near_duplicate_groups' => []];
        }

        $formatted = array_map(fn($it) => [
            'id' => (int)$it['id'],
            'file_hash' => (string)$it['file_hash'],
            'perceptual_hash' => (string)$it['perceptual_hash'],
        ], $items);

        $res = $this->aiClient->detectDuplicates($formatted);
        if (!$res || empty($res['data'])) {
            return ['exact_duplicate_groups' => [], 'near_duplicate_groups' => []];
        }

        // Hydrate groups with screenshot objects
        $data = $res['data'];
        $hydrate = function(array $ids) use ($userId): array {
            $screenshots = [];
            foreach ($ids as $id) {
                $s = $this->screenshotRepo->findById((int)$id, $userId);
                if ($s) {
                    $screenshots[] = $s->toArray();
                }
            }
            return $screenshots;
        };

        if (!empty($data['exact_duplicate_groups'])) {
            foreach ($data['exact_duplicate_groups'] as &$grp) {
                $grp['screenshots'] = $hydrate($grp['ids'] ?? []);
            }
        }
        if (!empty($data['near_duplicate_groups'])) {
            foreach ($data['near_duplicate_groups'] as &$grp) {
                $grp['screenshots'] = $hydrate($grp['duplicate_ids'] ?? []);
            }
        }

        return $data;
    }

    public function correctCategory(int $screenshotId, string $newCategory, int $userId): Screenshot
    {
        $screenshot = $this->screenshotRepo->findById($screenshotId, $userId);
        if (!$screenshot) {
            throw new \InvalidArgumentException('Screenshot not found.');
        }

        $origCategory = $screenshot->category;
        $origConf = $screenshot->confidence > 0 ? $screenshot->confidence : $screenshot->classification_confidence;

        // Log user correction for future ML retraining
        $this->screenshotRepo->logCorrection($userId, $screenshotId, $origCategory, $origConf, $newCategory, substr($screenshot->ocr_text ?? '', 0, 300));
        $this->aiClient->logCorrection($screenshotId, $origCategory, $origConf, $newCategory, substr($screenshot->ocr_text ?? '', 0, 300));

        // Update screenshot record
        $this->screenshotRepo->update($screenshotId, $userId, [
            'category' => $newCategory,
            'user_corrected_category' => $newCategory,
            'user_corrected_at' => date('Y-m-d H:i:s'),
            'confidence' => 1.0,
        ]);

        return $this->screenshotRepo->findById($screenshotId, $userId);
    }

    public function bulkAnalyze(array $screenshotIds, int $userId): array
    {
        $results = [];
        foreach ($screenshotIds as $id) {
            try {
                $results[] = $this->analyze((int)$id, $userId)->toArray();
            } catch (\Throwable $e) {
                Logger::error("Bulk analyze failed for ID {$id}", [
                    'exception' => get_class($e),
                ]);
            }
        }
        return $results;
    }

    public function moveToTrash(int $id, int $userId): bool
    {
        $screenshot = $this->screenshotRepo->findById($id, $userId);
        if (!$screenshot) {
            throw new \InvalidArgumentException('Screenshot not found.');
        }

        $this->screenshotRepo->softDelete($id, $userId);

        $purgeDueAt = date('Y-m-d H:i:s', strtotime('+30 days'));
        $pdo = \App\Core\Database::getConnection();
        $stmt = $pdo->prepare(
            'INSERT INTO trash_items (user_id, screenshot_id, original_category, original_title, file_size, trashed_at, purge_due_at)
             VALUES (?, ?, ?, ?, ?, NOW(), ?)
             ON DUPLICATE KEY UPDATE is_restored = 0, purge_due_at = VALUES(purge_due_at)'
        );
        return $stmt->execute([
            $userId,
            $id,
            $screenshot->category,
            $screenshot->extracted_title,
            $screenshot->file_size,
            $purgeDueAt,
        ]);
    }
}
