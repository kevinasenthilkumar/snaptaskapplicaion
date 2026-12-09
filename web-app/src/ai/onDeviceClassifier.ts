import type { AlternativePrediction } from '@/types/api'

export interface ExportedModelData {
  version: number
  classes: string[]
  vocabulary: Record<string, number>
  idf: number[]
  ngram_range: [number, number]
  sublinear_tf: boolean
  lowercase: boolean
  confidence_threshold: number
  folds: Array<{
    coef: number[][]
    intercept: number[]
    calibrators: Array<{ a: number; b: number }>
  }>
}

export interface OnDeviceClassificationResult {
  category: string
  confidence: number
  alternatives: AlternativePrediction[]
  title: string | null
  eventDate: string | null
}

const OTHER_CATEGORY = 'Other'
const MIN_TEXT_LENGTH = 5
const ALTERNATIVE_MIN_PROB = 0.05
const TOKEN_REGEX = /[\p{L}\p{N}_]{2,}/gu
const ISO_DATE_REGEX = /\b(20\d{2})-(0[1-9]|1[0-2])-(0[1-9]|[12]\d|3[01])\b/
const DMY_DATE_REGEX =
  /\b(0?[1-9]|[12]\d|3[01])[-\s](Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*[-\s,]+((?:20)?\d{2})\b/i

const MONTH_MAP: Record<string, string> = {
  jan: '01',
  feb: '02',
  mar: '03',
  apr: '04',
  may: '05',
  jun: '06',
  jul: '07',
  aug: '08',
  sep: '09',
  oct: '10',
  nov: '11',
  dec: '12',
}

/**
 * Pure TypeScript inference engine matching Android `OnDeviceModelClassifier.kt` and
 * the trained scikit-learn Pipeline (`TfidfVectorizer(ngram_range=(1,2), sublinear_tf=True)` +
 * `CalibratedClassifierCV(LogisticRegression, method='sigmoid', cv=3)`) exported into
 * `/snaptask_classifier_model.json`.
 *
 * Executes 100% locally in browser RAM without calling any backend or Python API.
 */
export class OnDeviceModelClassifier {
  private readonly classes: string[]
  private readonly vocabulary: Record<string, number>
  private readonly idf: Float64Array
  private readonly minNgram: number
  private readonly maxNgram: number
  private readonly sublinearTf: boolean
  private readonly lowercase: boolean
  private readonly confidenceThreshold: number
  private readonly folds: Array<{
    coef: Float64Array[]
    intercept: Float64Array
    calA: Float64Array
    calB: Float64Array
  }>

  constructor(model: ExportedModelData) {
    this.classes = [...model.classes]
    this.vocabulary = model.vocabulary
    this.idf = Float64Array.from(model.idf)
    this.minNgram = model.ngram_range?.[0] ?? 1
    this.maxNgram = model.ngram_range?.[1] ?? 2
    this.sublinearTf = model.sublinear_tf ?? true
    this.lowercase = model.lowercase ?? true
    this.confidenceThreshold = model.confidence_threshold ?? 0.2

    this.folds = model.folds.map((fold) => ({
      coef: fold.coef.map((row) => Float64Array.from(row)),
      intercept: Float64Array.from(fold.intercept),
      calA: Float64Array.from(fold.calibrators.map((c) => c.a)),
      calB: Float64Array.from(fold.calibrators.map((c) => c.b)),
    }))
  }

  classify(text: string, fallbackFileName?: string | null): OnDeviceClassificationResult {
    const trimmed = text.trim()
    const extractedTitle = this.extractTitle(text) ?? fallbackFileName ?? null
    const extractedDate = this.extractIsoDate(text)

    if (trimmed.length < MIN_TEXT_LENGTH) {
      return {
        category: OTHER_CATEGORY,
        confidence: this.confidenceThreshold,
        alternatives: [],
        title: extractedTitle,
        eventDate: extractedDate,
      }
    }

    const tfidf = this.vectorize(trimmed)
    if (tfidf.size === 0) {
      return {
        category: OTHER_CATEGORY,
        confidence: this.confidenceThreshold,
        alternatives: [],
        title: extractedTitle,
        eventDate: extractedDate,
      }
    }

    const nClasses = this.classes.length
    const avgProbs = new Float64Array(nClasses)

    for (const fold of this.folds) {
      const foldProbs = new Float64Array(nClasses)
      let probSum = 0

      for (let c = 0; c < nClasses; c += 1) {
        let logit = fold.intercept[c]
        const weights = fold.coef[c]
        for (const [termIdx, value] of tfidf.entries()) {
          logit += weights[termIdx] * value
        }
        const z = fold.calA[c] * logit + fold.calB[c]
        const clampedZ = Math.max(-500, Math.min(500, z))
        const calibrated = 1.0 / (1.0 + Math.exp(clampedZ))
        foldProbs[c] = calibrated
        probSum += calibrated
      }

      if (probSum > 0) {
        for (let c = 0; c < nClasses; c += 1) {
          avgProbs[c] += foldProbs[c] / probSum
        }
      }
    }

    const foldCount = Math.max(1, this.folds.length)
    for (let c = 0; c < nClasses; c += 1) {
      avgProbs[c] /= foldCount
    }

    let bestIdx = 0
    for (let c = 1; c < nClasses; c += 1) {
      if (avgProbs[c] > avgProbs[bestIdx]) {
        bestIdx = c
      }
    }

    const topProb = avgProbs[bestIdx]
    const finalCategory =
      topProb < this.confidenceThreshold ? OTHER_CATEGORY : this.classes[bestIdx]

    const alternatives: AlternativePrediction[] = []
    const rankedIndices = Array.from({ length: nClasses }, (_, i) => i)
      .filter((i) => i !== bestIdx && avgProbs[i] >= ALTERNATIVE_MIN_PROB)
      .sort((a, b) => avgProbs[b] - avgProbs[a])
      .slice(0, 3)

    for (const idx of rankedIndices) {
      alternatives.push({
        category: this.classes[idx],
        confidence: Number(avgProbs[idx].toFixed(4)),
      })
    }

    return {
      category: finalCategory,
      confidence: Number(topProb.toFixed(4)),
      alternatives,
      title: extractedTitle,
      eventDate: extractedDate,
    }
  }

  private vectorize(rawText: string): Map<number, number> {
    const prepared = this.lowercase ? rawText.toLowerCase() : rawText
    const tokens = Array.from(prepared.matchAll(TOKEN_REGEX), (m) => m[0])
    if (tokens.length === 0) return new Map()

    const counts = new Map<number, number>()

    if (this.minNgram <= 1 && this.maxNgram >= 1) {
      for (const token of tokens) {
        const idx = this.vocabulary[token]
        if (idx !== undefined) {
          counts.set(idx, (counts.get(idx) ?? 0) + 1)
        }
      }
    }

    if (this.minNgram <= 2 && this.maxNgram >= 2 && tokens.length >= 2) {
      for (let i = 0; i < tokens.length - 1; i += 1) {
        const bigram = `${tokens[i]} ${tokens[i + 1]}`
        const idx = this.vocabulary[bigram]
        if (idx !== undefined) {
          counts.set(idx, (counts.get(idx) ?? 0) + 1)
        }
      }
    }

    if (counts.size === 0) return new Map()

    const weights = new Map<number, number>()
    let normSq = 0
    for (const [idx, count] of counts.entries()) {
      const tf = this.sublinearTf ? 1.0 + Math.log(count) : count
      const w = tf * this.idf[idx]
      weights.set(idx, w)
      normSq += w * w
    }

    if (normSq <= 0) return new Map()
    const invNorm = 1.0 / Math.sqrt(normSq)
    for (const [idx, w] of weights.entries()) {
      weights.set(idx, w * invNorm)
    }

    return weights
  }

  private extractTitle(text: string): string | null {
    const lines = text
      .split(/\r?\n/)
      .map((l) => l.trim())
      .filter((l) => l.length > 3)

    return (
      lines.find(
        (line) =>
          !/lte/i.test(line) &&
          !/100%/i.test(line) &&
          !/volte/i.test(line) &&
          line.length >= 5 &&
          line.length <= 64
      ) ?? null
    )
  }

  extractIsoDate(text: string): string | null {
    const isoMatch = text.match(ISO_DATE_REGEX)
    if (isoMatch) return isoMatch[0]

    const dmyMatch = text.match(DMY_DATE_REGEX)
    if (dmyMatch) {
      const day = dmyMatch[1].padStart(2, '0')
      const monthNum = MONTH_MAP[dmyMatch[2].slice(0, 3).toLowerCase()]
      if (!monthNum) return null
      const year = dmyMatch[3].length === 2 ? `20${dmyMatch[3]}` : dmyMatch[3]
      return `${year}-${monthNum}-${day}`
    }

    return null
  }
}

let cachedClassifierPromise: Promise<OnDeviceModelClassifier> | null = null

export async function getOnDeviceClassifier(): Promise<OnDeviceModelClassifier> {
  if (!cachedClassifierPromise) {
    cachedClassifierPromise = fetch('/snaptask_classifier_model.json', {
      cache: 'force-cache',
    })
      .then(async (res) => {
        if (!res.ok) {
          throw new Error(`Failed to load on-device model (${res.status})`)
        }
        const data = (await res.json()) as ExportedModelData
        return new OnDeviceModelClassifier(data)
      })
      .catch((err) => {
        cachedClassifierPromise = null
        throw err
      })
  }
  return cachedClassifierPromise
}
