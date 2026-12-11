import {
  cosineSimilarity,
  decodeBufferToFloat32,
  type IndexedPhotoRecord,
} from '@/storage/assistantIndexDb'
import type { QueryTextEmbedderWeb } from '@/ai/webMultimodalEmbedder'
import { parseNaturalLanguageQuery, type ParsedQuery } from '@/ai/queryUnderstanding'

/**
 * Central minimum relevance threshold (strictly > 60%).
 * Tune this single constant after testing with real images.
 */
export const MIN_RELEVANCE_THRESHOLD = 0.6
export const EMPTY_RESULTS_MESSAGE = 'No relevant photos found. Try different keywords.'

const TEXT_QUERY_CUE_WORDS = new Set([
  'screenshot',
  'screenshots',
  'screen',
  'profile',
  'setup',
  'settings',
  'login',
  'signup',
  'register',
  'dashboard',
  'page',
  'app',
  'form',
  'document',
  'certificate',
  'id',
  'card',
  'pdf',
])

interface OcrScoreDetail {
  score: number
  reasons: string[]
  matchedCoreCount: number
  totalNonLocCore: number
  matchedLocation: boolean
}

export interface RetrievalMatchResult {
  record: IndexedPhotoRecord
  finalScore: number
  visualSimilarity: number
  textSimilarity: number
  ocrLexicalScore: number
  categoryScore: number
  metadataScore: number
  confidenceLabel: string
  matchReasons: string[]
}

export interface HybridRetrievalResponse {
  parsedQuery: ParsedQuery
  results: RetrievalMatchResult[]
  isAmbiguous: boolean
  clarificationPrompt: string | null
  emptyStateMessage: string | null
  modelUsed: boolean
  searchLatencyMs: number
  peopleCountLimitationNote: string | null
}

function scaleCosine(cos: number, minFloor: number, maxCeil: number): number {
  if (cos <= minFloor) return 0
  if (cos >= maxCeil) return 1
  return Math.max(0, Math.min(1, (cos - minFloor) / (maxCeil - minFloor)))
}

function containsWordOrPhrase(haystack: string, needle: string): boolean {
  if (!needle) return false
  const low = needle.toLowerCase()
  if (low.includes(' ')) return haystack.includes(low)
  const escaped = low.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')
  return new RegExp(`\\b${escaped}\\b`).test(haystack)
}

function computeOcrAndKeywordScore(
  parsed: ParsedQuery,
  item: IndexedPhotoRecord
): OcrScoreDetail {
  const hay = [item.ocrText, item.displayName, item.extractedTitle ?? '', item.extractedLocation ?? '']
    .join(' ')
    .toLowerCase()

  const nonLocCore = parsed.coreKeywords.filter((kw) => !parsed.locations.includes(kw))
  if (!hay.trim()) {
    return {
      score: 0,
      reasons: [],
      matchedCoreCount: 0,
      totalNonLocCore: nonLocCore.length,
      matchedLocation: false,
    }
  }

  const reasons: string[] = []
  let score = 0
  let matchedLocation = false

  if (parsed.locations.length > 0) {
    const matchedLocations = parsed.locations.filter((loc) => {
      const terms = [loc, ...parsed.expandedOcrTerms.filter((t) => t.length >= 3)]
      return terms.some((term) => containsWordOrPhrase(hay, term))
    })
    if (matchedLocations.length > 0) {
      matchedLocation = true
      score += 0.36
      reasons.push(
        `Matched location: ${matchedLocations.map((l) => l.charAt(0).toUpperCase() + l.slice(1)).join(', ')}`
      )
    } else if (parsed.needsDocumentText) {
      score -= 0.12
    }
  }

  let matchedCoreCount = 0
  if (nonLocCore.length > 0) {
    const matchedCore = nonLocCore.filter((kw) => containsWordOrPhrase(hay, kw))
    matchedCoreCount = matchedCore.length
    if (matchedCore.length > 0) {
      const coreWeight = parsed.locations.length === 0 ? 0.72 : 0.42
      score += (matchedCore.length / nonLocCore.length) * coreWeight
      if (parsed.locations.length === 0 && nonLocCore.length >= 2 && matchedCoreCount === nonLocCore.length) {
        score += 0.14
      }
      if (nonLocCore.length >= 2) {
        let hasAdjacentPhrase = false
        for (let i = 0; i < nonLocCore.length - 1; i++) {
          if (containsWordOrPhrase(hay, `${nonLocCore[i]} ${nonLocCore[i + 1]}`)) {
            hasAdjacentPhrase = true
            break
          }
        }
        if (hasAdjacentPhrase) score += 0.14
      }
      reasons.push(`OCR keywords: ${matchedCore.slice(0, 4).join(', ')}`)
    }
  }

  if (parsed.expandedOcrTerms.length > 0) {
    const synHits = Array.from(
      new Set(
        parsed.expandedOcrTerms.filter(
          (t) => !parsed.locations.includes(t) && !nonLocCore.includes(t) && containsWordOrPhrase(hay, t)
        )
      )
    )
    if (synHits.length > 0) {
      score += Math.min(4, synHits.length) * 0.07
      if (!reasons.some((r) => r.startsWith('OCR'))) {
        reasons.push(`Matched terms: ${synHits.slice(0, 3).join(', ')}`)
      }
    }
  }

  if (
    (parsed.intent === 'PEOPLE_PHOTO_SEARCH' || parsed.intent === 'VISUAL_SEARCH') &&
    item.ocrText.length > 80 &&
    matchedCoreCount === 0 &&
    reasons.length === 0
  ) {
    score -= 0.12
  }

  return {
    score: Math.max(0, Math.min(1, score)),
    reasons,
    matchedCoreCount,
    totalNonLocCore: nonLocCore.length,
    matchedLocation,
  }
}

function computeCategoryScore(
  parsed: ParsedQuery,
  item: IndexedPhotoRecord
): { score: number; reason: string | null } {
  if (parsed.targetCategories.length === 0) {
    if (
      (parsed.intent === 'PEOPLE_PHOTO_SEARCH' || parsed.intent === 'VISUAL_SEARCH') &&
      ['Other', 'Chats & Social', 'Travel'].includes(item.predictedCategory)
    ) {
      return { score: 0.3, reason: null }
    }
    return { score: 0, reason: null }
  }

  const catLower = item.predictedCategory.toLowerCase()
  const matched = parsed.targetCategories.some((c) => c.toLowerCase() === catLower)
  if (matched) {
    const weighted = 0.65 + 0.35 * Math.max(0, Math.min(1, item.categoryConfidence))
    return { score: weighted, reason: `Category: ${item.predictedCategory}` }
  }
  if (parsed.documentType === 'TRAIN_TICKET' && (catLower === 'tickets' || catLower === 'travel')) {
    return { score: 0.85, reason: `Category: ${item.predictedCategory}` }
  }
  return { score: 0, reason: null }
}

function computeMetadataScore(
  parsed: ParsedQuery,
  item: IndexedPhotoRecord
): { score: number; reasons: string[] } {
  let score = 0
  const reasons: string[] = []

  if (parsed.targetAmount !== null) {
    const targetAmt = parsed.targetAmount
    const amtInt = String(Math.round(targetAmt))
    if (item.extractedAmount !== null && Math.abs(item.extractedAmount - targetAmt) <= Math.max(1, targetAmt * 0.02)) {
      score += 0.65
      reasons.push(`Amount matched: ₹${amtInt}`)
    } else if (item.ocrText.includes(amtInt)) {
      score += 0.5
      reasons.push(`Matched amount text: ${amtInt}`)
    } else if (item.extractedAmount !== null) {
      score -= 0.2
    }
  }

  const dc = parsed.dateConstraint
  if (dc) {
    const capturedOk =
      dc.startMs !== undefined &&
      dc.endMs !== undefined &&
      item.capturedAtMs >= dc.startMs &&
      item.capturedAtMs <= dc.endMs
    const yrOk =
      dc.year !== undefined &&
      ((item.extractedDate?.includes(String(dc.year)) ?? false) ||
        item.ocrText.includes(String(dc.year)) ||
        new Date(item.capturedAtMs).getFullYear() === dc.year)
    if (capturedOk || yrOk) {
      score += 0.45
      if (dc.description) reasons.push(`Date matched: ${dc.description}`)
    }
  }

  return { score: Math.max(0, Math.min(1, score)), reasons }
}

export class HybridRetrievalEngine {
  private readonly textEmbedder: QueryTextEmbedderWeb
  private readonly minRelevanceThreshold: number

  constructor(
    textEmbedder: QueryTextEmbedderWeb,
    minRelevanceThreshold = MIN_RELEVANCE_THRESHOLD
  ) {
    this.textEmbedder = textEmbedder
    this.minRelevanceThreshold = minRelevanceThreshold
  }

  async search(
    rawQuery: string,
    candidates: IndexedPhotoRecord[],
    maxResults?: number
  ): Promise<HybridRetrievalResponse> {
    const t0 = performance.now()
    const parsed = parseNaturalLanguageQuery(rawQuery)

    if (!parsed.rawQuery) {
      return {
        parsedQuery: parsed,
        results: [],
        isAmbiguous: false,
        clarificationPrompt: null,
        emptyStateMessage: 'Enter a natural-language query like "Find my train ticket to Bangalore".',
        modelUsed: false,
        searchLatencyMs: 0,
        peopleCountLimitationNote: null,
      }
    }

    const active = candidates.filter((c) => c.indexingStatus === 'INDEXED' || c.ocrText.trim().length > 0)
    if (active.length === 0) {
      return {
        parsedQuery: parsed,
        results: [],
        isAmbiguous: false,
        clarificationPrompt: null,
        emptyStateMessage: 'No indexed photos available yet. Select and index a folder first.',
        modelUsed: false,
        searchLatencyMs: Math.round(performance.now() - t0),
        peopleCountLimitationNote: null,
      }
    }

    const queryVec = this.textEmbedder.isAvailable
      ? await this.textEmbedder.embedQuery(parsed.semanticQueryText)
      : null
    const modelUsed = queryVec !== null

    const scored: RetrievalMatchResult[] = []
    const seenIds = new Set<number>()

    for (const item of active) {
      if (seenIds.has(item.imageId)) continue
      seenIds.add(item.imageId)

      const imgVec = decodeBufferToFloat32(item.imageEmbedding)
      const txtVec = decodeBufferToFloat32(item.textEmbedding)

      const rawImgCos = queryVec && imgVec ? cosineSimilarity(queryVec, imgVec) : 0
      const rawTxtCos = queryVec && txtVec ? cosineSimilarity(queryVec, txtVec) : 0

      const normVisual = scaleCosine(rawImgCos, 0.2, 0.56)
      const normTextVec = scaleCosine(rawTxtCos, 0.3, 0.78)

      const ocrDetail = computeOcrAndKeywordScore(parsed, item)
      const ocrScore = ocrDetail.score
      const ocrReasons = ocrDetail.reasons
      const { score: catScore, reason: catReason } = computeCategoryScore(parsed, item)
      const { score: metaScore, reasons: metaReasons } = computeMetadataScore(parsed, item)

      const hasVectors = modelUsed && (imgVec !== null || txtVec !== null)
      const totalCore = ocrDetail.totalNonLocCore
      const matchedCore = ocrDetail.matchedCoreCount
      let finalScore = 0

      if (!hasVectors) {
        finalScore = ocrScore * 0.78 + catScore * 0.12 + metaScore * 0.1
        if (parsed.locations.length > 0 && !ocrDetail.matchedLocation) finalScore -= 0.25
        if (totalCore >= 2 && matchedCore === 0) finalScore = 0
      } else if (parsed.intent === 'DOCUMENT_SEARCH') {
        finalScore =
          normVisual * 0.2 + normTextVec * 0.26 + ocrScore * 0.36 + catScore * 0.12 + metaScore * 0.06
        if (ocrScore >= 0.65 && (matchedCore >= 1 || ocrDetail.matchedLocation)) finalScore += 0.08
        if (parsed.locations.length > 0) {
          finalScore += ocrDetail.matchedLocation ? 0.06 : -0.22
        }
        if (totalCore >= 1 && matchedCore === 0 && metaScore < 0.45) finalScore -= 0.18
      } else if (parsed.intent === 'PEOPLE_PHOTO_SEARCH' || parsed.intent === 'VISUAL_SEARCH') {
        const isDocLike =
          ['Bills & Payments', 'Receipts & Orders', 'Study & Notes', 'Tickets'].includes(item.predictedCategory) ||
          (item.ocrText.length > 80 && matchedCore === 0)
        const docPenalty = isDocLike ? 0.25 : 0
        finalScore =
          (ocrScore > 0.15
            ? normVisual * 0.62 + normTextVec * 0.14 + ocrScore * 0.16 + catScore * 0.04 + metaScore * 0.04
            : normVisual * 0.84 + normTextVec * 0.08 + ocrScore * 0.03 + catScore * 0.03 + metaScore * 0.02) -
          docPenalty
      } else {
        const expectsText =
          totalCore >= 2 ||
          Array.from(TEXT_QUERY_CUE_WORDS).some((cue) => containsWordOrPhrase(parsed.normalizedQuery, cue))
        if (expectsText) {
          finalScore =
            normVisual * 0.25 + normTextVec * 0.25 + ocrScore * 0.38 + catScore * 0.06 + metaScore * 0.06
          if (
            ocrScore >= 0.65 &&
            matchedCore >= Math.min(2, totalCore) &&
            (normVisual >= 0.2 || normTextVec >= 0.25)
          ) {
            finalScore += 0.1
          }
          if (totalCore >= 2 && matchedCore === 0) {
            const hasScreenshotWord =
              containsWordOrPhrase(parsed.normalizedQuery, 'screenshot') ||
              containsWordOrPhrase(parsed.normalizedQuery, 'screenshots')
            finalScore -= item.ocrText.trim().length > 20 || hasScreenshotWord ? 0.18 : 0.08
          } else if (totalCore >= 3 && matchedCore === 1) {
            finalScore -= 0.12
          }
        } else {
          finalScore = normVisual * 0.72 + normTextVec * 0.14 + ocrScore * 0.1 + catScore * 0.04
        }
      }

      finalScore = Math.max(0, Math.min(1, finalScore))
      const finalPercent = Math.round(finalScore * 100)
      const minPercent = Math.round(this.minRelevanceThreshold * 100)

      if (finalScore > this.minRelevanceThreshold && finalPercent > minPercent) {
        const reasons: string[] = [...ocrReasons]
        if (normVisual >= 0.65) reasons.push('Strong visual similarity')
        else if (normVisual >= 0.4) reasons.push('Visual semantic match')
        if (normTextVec >= 0.65 && ocrReasons.length === 0) {
          reasons.push('Strong text meaning match')
        } else if (normTextVec >= 0.4 && ocrReasons.length === 0) {
          reasons.push('Text semantic match')
        }
        if (catReason) reasons.push(catReason)
        reasons.push(...metaReasons)
        if (reasons.length === 0) reasons.push(`Matched category: ${item.predictedCategory}`)

        scored.push({
          record: item,
          finalScore,
          visualSimilarity: normVisual,
          textSimilarity: normTextVec,
          ocrLexicalScore: ocrScore,
          categoryScore: catScore,
          metadataScore: metaScore,
          confidenceLabel: finalScore >= 0.8 ? 'Strong match' : 'Relevant match',
          matchReasons: Array.from(new Set(reasons)),
        })
      }
    }

    const sorted = scored.sort(
      (a, b) =>
        b.finalScore - a.finalScore ||
        b.ocrLexicalScore - a.ocrLexicalScore ||
        b.record.capturedAtMs - a.record.capturedAtMs
    )
    const ranked = maxResults && maxResults > 0 ? sorted.slice(0, maxResults) : sorted

    const topScore = ranked[0]?.finalScore ?? 0
    const secondScore = ranked[1]?.finalScore ?? 0
    const isAmbiguous = ranked.length >= 2 && topScore - secondScore < 0.06 && topScore < 0.78

    const peopleCountLimitationNote =
      parsed.requestedGroupSize !== null
        ? `Showing approximate group/social matches via visual similarity. EmbeddingGemma 2 cannot guarantee an exact count of ${parsed.requestedGroupSize} people or recognize individuals' identities.`
        : parsed.intent === 'PEOPLE_PHOTO_SEARCH'
          ? 'Matched visually using on-device embeddings; faces and personal identities are never identified or stored.'
          : null

    const emptyStateMessage = ranked.length === 0 ? EMPTY_RESULTS_MESSAGE : null

    return {
      parsedQuery: parsed,
      results: ranked,
      isAmbiguous,
      clarificationPrompt:
        ranked.length > 0 && isAmbiguous
          ? `Found ${ranked.length} close matches for "${parsed.rawQuery}". Add a destination, amount, or date to narrow it down.`
          : null,
      emptyStateMessage,
      modelUsed,
      searchLatencyMs: Math.round(performance.now() - t0),
      peopleCountLimitationNote,
    }
  }
}
