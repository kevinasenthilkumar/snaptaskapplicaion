<?php
declare(strict_types=1);

namespace App\Repositories;

use App\Core\Database;
use App\Models\Screenshot;
use PDO;

class ScreenshotRepository
{
    private PDO $pdo;

    public function __construct()
    {
        $this->pdo = Database::getConnection();
    }

    public function create(array $data): Screenshot
    {
        $sql = 'INSERT INTO screenshots (
            user_id, local_media_id, file_path, file_name, file_hash, perceptual_hash, duplicate_group_id,
            mime_type, file_size, width, height, category, classification_confidence, confidence,
            alternatives_json, ocr_text, extracted_title, extracted_description, extracted_date, extracted_time,
            extracted_location, extracted_amount, extracted_currency, extracted_metadata_json, summary,
            is_sensitive, sensitive_types_json, source_app, status, is_kept, ai_metadata, captured_at
        ) VALUES (
            ?, ?, ?, ?, ?, ?, ?,
            ?, ?, ?, ?, ?, ?, ?,
            ?, ?, ?, ?, ?, ?,
            ?, ?, ?, ?, ?,
            ?, ?, ?, ?, ?, ?, ?
        )';

        $stmt = $this->pdo->prepare($sql);
        $stmt->execute([
            $data['user_id'],
            $data['local_media_id'] ?? null,
            $data['file_path'],
            $data['file_name'],
            $data['file_hash'],
            $data['perceptual_hash'] ?? null,
            $data['duplicate_group_id'] ?? null,
            $data['mime_type'] ?? 'image/png',
            $data['file_size'] ?? 0,
            $data['width'] ?? null,
            $data['height'] ?? null,
            $data['category'] ?? 'Other',
            $data['classification_confidence'] ?? 0.0,
            $data['confidence'] ?? ($data['classification_confidence'] ?? 0.0),
            isset($data['alternatives_json']) ? (is_string($data['alternatives_json']) ? $data['alternatives_json'] : json_encode($data['alternatives_json'])) : null,
            $data['ocr_text'] ?? null,
            $data['extracted_title'] ?? null,
            $data['extracted_description'] ?? null,
            $data['extracted_date'] ?? null,
            $data['extracted_time'] ?? null,
            $data['extracted_location'] ?? null,
            $data['extracted_amount'] ?? null,
            $data['extracted_currency'] ?? null,
            isset($data['extracted_metadata_json']) ? (is_string($data['extracted_metadata_json']) ? $data['extracted_metadata_json'] : json_encode($data['extracted_metadata_json'])) : null,
            $data['summary'] ?? null,
            $data['is_sensitive'] ?? 0,
            isset($data['sensitive_types_json']) ? (is_string($data['sensitive_types_json']) ? $data['sensitive_types_json'] : json_encode($data['sensitive_types_json'])) : null,
            $data['source_app'] ?? null,
            $data['status'] ?? 'pending',
            $data['is_kept'] ?? 0,
            isset($data['ai_metadata']) ? (is_string($data['ai_metadata']) ? $data['ai_metadata'] : json_encode($data['ai_metadata'])) : null,
            $data['captured_at'] ?? date('Y-m-d H:i:s'),
        ]);

        $id = (int)$this->pdo->lastInsertId();
        return $this->findById($id, (int)$data['user_id']);
    }

    public function findById(int $id, int $userId): ?Screenshot
    {
        $stmt = $this->pdo->prepare('SELECT * FROM screenshots WHERE id = ? AND user_id = ? AND deleted_at IS NULL LIMIT 1');
        $stmt->execute([$id, $userId]);
        $row = $stmt->fetchObject(Screenshot::class);
        return $row ?: null;
    }

    public function findOwnedById(int $id, int $userId): ?Screenshot
    {
        $stmt = $this->pdo->prepare('SELECT * FROM screenshots WHERE id = ? AND user_id = ? LIMIT 1');
        $stmt->execute([$id, $userId]);
        $row = $stmt->fetchObject(Screenshot::class);
        return $row ?: null;
    }

    public function findByHash(string $hash, int $userId): ?Screenshot
    {
        $stmt = $this->pdo->prepare('SELECT * FROM screenshots WHERE file_hash = ? AND user_id = ? AND deleted_at IS NULL LIMIT 1');
        $stmt->execute([$hash, $userId]);
        $row = $stmt->fetchObject(Screenshot::class);
        return $row ?: null;
    }

    public function findByPerceptualHash(string $pHash, int $userId): ?Screenshot
    {
        $stmt = $this->pdo->prepare('SELECT * FROM screenshots WHERE perceptual_hash = ? AND user_id = ? AND deleted_at IS NULL LIMIT 1');
        $stmt->execute([$pHash, $userId]);
        $row = $stmt->fetchObject(Screenshot::class);
        return $row ?: null;
    }

    public function getList(int $userId, array $filters = [], int $page = 1, int $limit = 20): array
    {
        $where = ['user_id = ?', 'deleted_at IS NULL'];
        $params = [$userId];

        if (!empty($filters['category'])) {
            $where[] = 'category = ?';
            $params[] = $filters['category'];
        }

        if (!empty($filters['status'])) {
            $where[] = 'status = ?';
            $params[] = $filters['status'];
        }

        if (isset($filters['is_kept'])) {
            $where[] = 'is_kept = ?';
            $params[] = $filters['is_kept'] ? 1 : 0;
        }

        $whereClause = implode(' AND ', $where);

        $countStmt = $this->pdo->prepare("SELECT COUNT(*) FROM screenshots WHERE {$whereClause}");
        $countStmt->execute($params);
        $total = (int)$countStmt->fetchColumn();

        $offset = ($page - 1) * $limit;
        $order = $filters['order'] ?? 'uploaded_at DESC';

        $sql = "SELECT * FROM screenshots WHERE {$whereClause} ORDER BY {$order} LIMIT {$limit} OFFSET {$offset}";
        $stmt = $this->pdo->prepare($sql);
        $stmt->execute($params);
        $items = $stmt->fetchAll(PDO::FETCH_CLASS, Screenshot::class);

        return [
            'items' => $items,
            'total' => $total,
            'page' => $page,
            'limit' => $limit,
            'total_pages' => (int)ceil($total / max(1, $limit)),
        ];
    }

    public function search(int $userId, string $query, int $limit = 30): array
    {
        $like = '%' . trim($query) . '%';
        $sql = 'SELECT * FROM screenshots 
                WHERE user_id = ? AND deleted_at IS NULL 
                  AND (extracted_title LIKE ? OR ocr_text LIKE ? OR category LIKE ? OR extracted_location LIKE ? OR summary LIKE ?)
                ORDER BY uploaded_at DESC LIMIT ?';
        
        $stmt = $this->pdo->prepare($sql);
        $stmt->bindValue(1, $userId, PDO::PARAM_INT);
        $stmt->bindValue(2, $like, PDO::PARAM_STR);
        $stmt->bindValue(3, $like, PDO::PARAM_STR);
        $stmt->bindValue(4, $like, PDO::PARAM_STR);
        $stmt->bindValue(5, $like, PDO::PARAM_STR);
        $stmt->bindValue(6, $like, PDO::PARAM_STR);
        $stmt->bindValue(7, $limit, PDO::PARAM_INT);
        $stmt->execute();

        return $stmt->fetchAll(PDO::FETCH_CLASS, Screenshot::class);
    }

    public function getActiveForSemanticSearch(int $userId): array
    {
        $sql = 'SELECT s.id, s.extracted_title as title, s.ocr_text, s.category, e.vector_json
                FROM screenshots s
                LEFT JOIN screenshot_embeddings e ON s.id = e.screenshot_id
                WHERE s.user_id = ? AND s.deleted_at IS NULL';
        $stmt = $this->pdo->prepare($sql);
        $stmt->execute([$userId]);
        $rows = $stmt->fetchAll(PDO::FETCH_ASSOC);

        $candidates = [];
        foreach ($rows as $r) {
            $candidates[] = [
                'id' => (int)$r['id'],
                'title' => $r['title'] ?? '',
                'ocr_text' => $r['ocr_text'] ?? '',
                'category' => $r['category'] ?? 'Other',
                'vector' => !empty($r['vector_json']) ? json_decode($r['vector_json'], true) : null,
            ];
        }
        return $candidates;
    }

    public function saveEmbedding(int $userId, int $screenshotId, array $vector): bool
    {
        $stmt = $this->pdo->prepare('
            INSERT INTO screenshot_embeddings (user_id, screenshot_id, vector_json, token_count, updated_at)
            VALUES (?, ?, ?, ?, NOW())
            ON DUPLICATE KEY UPDATE vector_json = VALUES(vector_json), updated_at = NOW()
        ');
        return $stmt->execute([
            $userId,
            $screenshotId,
            json_encode($vector),
            count($vector)
        ]);
    }

    public function getAllActiveForDuplicates(int $userId): array
    {
        $stmt = $this->pdo->prepare('
            SELECT id, file_hash, COALESCE(perceptual_hash, "") as perceptual_hash
            FROM screenshots
            WHERE user_id = ? AND deleted_at IS NULL
        ');
        $stmt->execute([$userId]);
        return $stmt->fetchAll(PDO::FETCH_ASSOC);
    }

    public function logCorrection(int $userId, int $screenshotId, string $origPred, float $origConf, string $newCat, ?string $snippet): bool
    {
        $stmt = $this->pdo->prepare('
            INSERT INTO user_corrections (user_id, screenshot_id, original_prediction, original_confidence, corrected_category, ocr_text_snippet)
            VALUES (?, ?, ?, ?, ?, ?)
        ');
        return $stmt->execute([$userId, $screenshotId, $origPred, $origConf, $newCat, $snippet]);
    }

    public function update(int $id, int $userId, array $data): bool
    {
        $fields = [];
        $params = [];

        $allowed = [
            'category', 'classification_confidence', 'confidence', 'alternatives_json',
            'ocr_text', 'extracted_title', 'extracted_description', 'extracted_date', 'extracted_time',
            'extracted_location', 'extracted_amount', 'extracted_currency', 'extracted_metadata_json',
            'summary', 'is_sensitive', 'sensitive_types_json', 'duplicate_group_id',
            'user_corrected_category', 'user_corrected_at', 'source_app', 'status', 'is_kept',
            'ai_metadata', 'perceptual_hash'
        ];

        foreach ($allowed as $col) {
            if (array_key_exists($col, $data)) {
                $fields[] = "`{$col}` = ?";
                $val = $data[$col];
                if (in_array($col, ['ai_metadata', 'alternatives_json', 'extracted_metadata_json', 'sensitive_types_json']) && is_array($val)) {
                    $val = json_encode($val);
                }
                $params[] = $val;
            }
        }

        if (empty($fields)) {
            return false;
        }

        $params[] = $id;
        $params[] = $userId;
        $sql = 'UPDATE screenshots SET ' . implode(', ', $fields) . ', updated_at = NOW() WHERE id = ? AND user_id = ?';
        $stmt = $this->pdo->prepare($sql);
        return $stmt->execute($params);
    }

    public function softDelete(int $id, int $userId): bool
    {
        $stmt = $this->pdo->prepare('UPDATE screenshots SET deleted_at = NOW(), status = "deleted" WHERE id = ? AND user_id = ?');
        return $stmt->execute([$id, $userId]);
    }

    public function restore(int $id, int $userId): bool
    {
        $stmt = $this->pdo->prepare('UPDATE screenshots SET deleted_at = NULL, status = "classified" WHERE id = ? AND user_id = ?');
        return $stmt->execute([$id, $userId]);
    }

    public function hardDelete(int $id, int $userId): bool
    {
        $stmt = $this->pdo->prepare('DELETE FROM screenshots WHERE id = ? AND user_id = ?');
        return $stmt->execute([$id, $userId]);
    }

    public function getStats(int $userId): array
    {
        $stmt = $this->pdo->prepare('
            SELECT 
                COUNT(*) as total_screenshots,
                SUM(CASE WHEN is_kept = 1 THEN 1 ELSE 0 END) as kept_count,
                COALESCE(SUM(file_size), 0) as total_bytes
            FROM screenshots 
            WHERE user_id = ? AND deleted_at IS NULL
        ');
        $stmt->execute([$userId]);
        $res = $stmt->fetch(PDO::FETCH_ASSOC);

        // Fetch counts by category
        $catStmt = $this->pdo->prepare('
            SELECT category, COUNT(*) as cnt
            FROM screenshots
            WHERE user_id = ? AND deleted_at IS NULL
            GROUP BY category
        ');
        $catStmt->execute([$userId]);
        $catRows = $catStmt->fetchAll(PDO::FETCH_KEY_PAIR);

        return [
            'total_screenshots' => (int)($res['total_screenshots'] ?? 0),
            'categories' => $catRows,
            'kept_count' => (int)($res['kept_count'] ?? 0),
            'total_bytes' => (int)($res['total_bytes'] ?? 0),
            'total_mb' => round((int)($res['total_bytes'] ?? 0) / 1024 / 1024, 2),
        ];
    }
}
