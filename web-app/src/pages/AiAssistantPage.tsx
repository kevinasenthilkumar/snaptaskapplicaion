import { useEffect, useRef, useState, type ChangeEvent, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import {
  Activity,
  AlertTriangle,
  BrainCircuit,
  CalendarClock,
  CheckCircle2,
  Cpu,
  History,
  RefreshCw,
  ScanSearch,
  Send,
  Sparkles,
  Upload,
} from 'lucide-react'
import { PocketDollMascot } from '@/components/PocketDollMascot'
import { ProtectedScreenshotThumb } from '@/components/ProtectedScreenshotThumb'
import {
  Badge,
  Button,
  Card,
  CategoryBadge,
  EmptyState,
  InfoNote,
  SearchInput,
  SectionHeader,
  Select,
  SkeletonCard,
  Textarea,
} from '@/components/ui'
import { useToast } from '@/hooks/useToast'
import { aiService, normalizeApiError, screenshotService } from '@/services'
import type { Screenshot } from '@/types/api'
import { ROUTES, SCREENSHOT_CATEGORIES } from '@/utilities/navigation'

interface AiHealthPayload {
  status?: string
  online?: boolean
  ocr_engine?: string
  version?: string
}

interface ClassifyResultPayload {
  category?: string
  confidence?: number
  alternatives?: Array<{ category: string; confidence: number }>
  matched_keywords?: string[]
  reasons?: string[]
}

interface ExtractDatesResultPayload {
  primary_date?: string | null
  primary_time?: string | null
  dates?: Array<Record<string, unknown>>
}

const SAMPLE_SNIPPETS = [
  {
    label: 'Flight Boarding Pass',
    text: 'IndiGo 6E-214 Mumbai BOM to Bengaluru BLR Departure 2026-12-22 08:45 Gate 14 PNR XY92K INR 5420',
  },
  {
    label: 'Electricity Bill Due',
    text: 'BESCOM Electricity Invoice Total Amount Due Rs. 2,140.00 Due Date 2026-12-18 Consumer No 449102',
  },
  {
    label: 'Recipe Note',
    text: 'Garlic butter mushroom pasta recipe ingredients: olive oil, spaghetti, parmesan cheese, herbs, 20 mins',
  },
] as const

const SUGGESTED_QUERIES = [
  'flight boarding pass ticket',
  'electricity bill payment due',
  'recipe pasta dinner',
  'exam study lecture notes',
] as const

export function AiAssistantPage() {
  const { showToast } = useToast()
  const previewInputRef = useRef<HTMLInputElement | null>(null)

  const [health, setHealth] = useState<AiHealthPayload | null>(null)
  const [healthLoading, setHealthLoading] = useState(true)
  const [healthError, setHealthError] = useState<string | null>(null)
  const [healthNonce, setHealthNonce] = useState(0)

  // Semantic Vector Retrieval (RAG retrieval over screenshot_embeddings)
  const [query, setQuery] = useState('')
  const [searching, setSearching] = useState(false)
  const [searchError, setSearchError] = useState<string | null>(null)
  const [semanticResults, setSemanticResults] = useState<Screenshot[] | null>(null)
  const [queryHistory, setQueryHistory] = useState<string[]>([])
  const [correctionCategory, setCorrectionCategory] = useState<Record<number, string>>({})

  // NLP Classifier & Date Extraction Playground
  const [ocrInput, setOcrInput] = useState('')
  const [runningNlp, setRunningNlp] = useState(false)
  const [nlpError, setNlpError] = useState<string | null>(null)
  const [classifyResult, setClassifyResult] = useState<ClassifyResultPayload | null>(null)
  const [datesResult, setDatesResult] = useState<ExtractDatesResultPayload | null>(null)

  // Single-image live AI pipeline inspection
  const [analyzingImage, setAnalyzingImage] = useState(false)
  const [imageAnalysis, setImageAnalysis] = useState<Record<string, unknown> | null>(null)

  useEffect(() => {
    let active = true
    aiService
      .getHealth()
      .then((res) => {
        if (active) {
          setHealth(res as AiHealthPayload)
          setHealthError(null)
        }
      })
      .catch((error) => {
        if (active) setHealthError(normalizeApiError(error).message)
      })
      .finally(() => {
        if (active) setHealthLoading(false)
      })

    return () => {
      active = false
    }
  }, [healthNonce])

  async function runSemanticSearch(explicitQuery?: string) {
    const q = (explicitQuery ?? query).trim()
    if (!q) return
    if (explicitQuery !== undefined) setQuery(explicitQuery)

    setSearching(true)
    setSearchError(null)
    try {
      const res = await screenshotService.searchSemantic(q)
      setSemanticResults(res.screenshots ?? [])
      setQueryHistory((prev) => [q, ...prev.filter((item) => item !== q)].slice(0, 6))
    } catch (error) {
      const apiErr = normalizeApiError(error)
      setSearchError(apiErr.message)
      showToast({ tone: 'error', title: 'Semantic retrieval failed', description: apiErr.message })
    } finally {
      setSearching(false)
    }
  }

  async function handleSubmitCorrection(screenshotId: number) {
    const chosen = correctionCategory[screenshotId]
    if (!chosen) return
    try {
      const updated = await screenshotService.correctCategory(screenshotId, chosen)
      setSemanticResults((prev) =>
        prev ? prev.map((s) => (s.id === screenshotId ? updated : s)) : prev
      )
      showToast({
        tone: 'success',
        title: 'Feedback logged',
        description: `Updated category to ${chosen} for future training.`,
      })
    } catch (error) {
      showToast({
        tone: 'error',
        title: 'Correction failed',
        description: normalizeApiError(error).message,
      })
    }
  }

  async function handleRunNlpPipeline(event?: FormEvent) {
    event?.preventDefault()
    if (!ocrInput.trim()) return
    setRunningNlp(true)
    setNlpError(null)
    try {
      const [cls, dts] = await Promise.all([
        aiService.classifyText(ocrInput.trim()),
        aiService.extractDates(ocrInput.trim()),
      ])
      setClassifyResult(cls as ClassifyResultPayload)
      setDatesResult(dts as ExtractDatesResultPayload)
    } catch (error) {
      const msg = normalizeApiError(error).message
      setNlpError(msg)
      showToast({ tone: 'error', title: 'NLP analysis failed', description: msg })
    } finally {
      setRunningNlp(false)
    }
  }

  async function handlePreviewFileChange(event: ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0]
    event.target.value = ''
    if (!file) return
    setAnalyzingImage(true)
    try {
      const result = await aiService.analyzeScreenshot(file)
      setImageAnalysis(result)
      showToast({ tone: 'success', title: 'Live OCR & AI analysis finished' })
    } catch (error) {
      showToast({
        tone: 'error',
        title: 'Image analysis failed',
        description: normalizeApiError(error).message,
      })
    } finally {
      setAnalyzingImage(false)
    }
  }

  return (
    <div className="space-y-6">
      <input
        ref={previewInputRef}
        type="file"
        accept="image/png,image/jpeg,image/webp"
        onChange={handlePreviewFileChange}
        className="sr-only"
      />

      <SectionHeader
        eyebrow="ML & Vector Retrieval"
        title="AI & Semantic Search Hub"
        subtitle="Query your screenshot library with LSA vector embeddings and test the calibrated TF-IDF + OCR pipeline."
        action={
          <div className="flex flex-wrap items-center gap-3">
            <PocketDollMascot size="md" mood={searching || runningNlp ? 'happy' : 'curious'} />
            <Button
              variant="secondary"
              size="sm"
              leftIcon={<Upload className="h-3.5 w-3.5" />}
              onClick={() => previewInputRef.current?.click()}
              isLoading={analyzingImage}
            >
              Inspect Image via AI
            </Button>
            <Button
              variant="ghost"
              size="sm"
              leftIcon={<RefreshCw className="h-3.5 w-3.5" />}
              onClick={() => {
                setHealthLoading(true)
                setHealthNonce((n) => n + 1)
              }}
            >
              Check AI Engine
            </Button>
          </div>
        }
      />

      {/* AI Microservice Health Bar */}
      <Card padding="md" className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-3">
          <div className="flex h-10 w-10 items-center justify-center rounded-xl border border-gold-primary/35 bg-gold-primary/15 text-gold-primary">
            <Cpu className="h-5 w-5" />
          </div>
          <div>
            <p className="text-sm font-semibold text-white">FastAPI AI Microservice</p>
            <p className="text-xs text-slate-muted">
              {healthLoading
                ? 'Checking AI service health...'
                : healthError
                  ? healthError
                  : `Engine: ${health?.ocr_engine ?? 'tesseract'} · Classifier: Calibrated TF-IDF + LogisticRegression · Retrieval: 64-D LSA Cosine`}
            </p>
          </div>
        </div>
        <Badge tone={health?.online ? 'success' : 'danger'} icon={<Activity className="h-3 w-3" />}>
          {health?.online ? `Online v${health.version ?? '1.0.0'}` : 'Offline'}
        </Badge>
      </Card>

      <InfoNote>
        <div className="flex items-start gap-2">
          <BrainCircuit className="mt-0.5 h-4 w-4 shrink-0 text-gold-primary" />
          <span>
            SnapTask uses an on-premise scikit-learn NLP classifier, regex/dateparser entity
            extractor, Tesseract OCR, and 64-D LSA dense vector embeddings stored in MySQL
            (<code className="text-white">screenshot_embeddings</code>) for cosine-similarity
            retrieval. Queries below invoke the live PHP proxy and Python FastAPI service directly.
          </span>
        </div>
      </InfoNote>

      {/* Section 1: Natural Language Semantic Retrieval (Vector RAG Search) */}
      <Card padding="lg" className="space-y-4">
        <SectionHeader
          eyebrow="Semantic Vector Retrieval"
          title="Search Your Screenshots by Meaning"
          subtitle="Matches natural language queries against your indexed screenshot_embeddings via cosine similarity."
        />

        <div className="flex flex-col gap-3 sm:flex-row">
          <div className="flex-1">
            <SearchInput
              value={query}
              onChange={setQuery}
              onSubmit={() => void runSemanticSearch()}
              placeholder="Ask in plain language (e.g. 'flight ticket next week' or 'power bill due')..."
              shortcutHint="Enter"
            />
          </div>
          <Button
            variant="primary"
            size="md"
            leftIcon={<ScanSearch className="h-4 w-4" />}
            onClick={() => void runSemanticSearch()}
            isLoading={searching}
            disabled={!query.trim()}
          >
            Search Library
          </Button>
        </div>

        <div className="flex flex-wrap items-center gap-2 text-xs">
          <span className="text-slate-dim">Try query:</span>
          {SUGGESTED_QUERIES.map((q) => (
            <button
              key={q}
              type="button"
              onClick={() => void runSemanticSearch(q)}
              className="rounded-full border border-midnight-border bg-midnight-secondary px-3 py-1 text-slate-muted transition-colors hover:border-gold-primary/50 hover:text-gold-primary cursor-pointer"
            >
              {q}
            </button>
          ))}
        </div>

        {queryHistory.length > 0 ? (
          <div className="flex flex-wrap items-center gap-2 border-t border-midnight-border pt-3 text-xs">
            <span className="inline-flex items-center gap-1 text-slate-dim">
              <History className="h-3.5 w-3.5" />
              Session queries:
            </span>
            {queryHistory.map((item) => (
              <button
                key={item}
                type="button"
                onClick={() => void runSemanticSearch(item)}
                className="rounded-lg bg-midnight-elevated px-2.5 py-1 text-slate-muted hover:text-white cursor-pointer"
              >
                {item}
              </button>
            ))}
          </div>
        ) : null}

        {searchError ? (
          <div className="flex items-center justify-between gap-3 rounded-2xl border border-danger/45 bg-danger/10 p-4 text-xs text-white">
            <span className="flex items-center gap-2">
              <AlertTriangle className="h-4 w-4 text-danger" />
              {searchError}
            </span>
            <Button variant="secondary" size="sm" onClick={() => void runSemanticSearch()}>
              Retry
            </Button>
          </div>
        ) : searching ? (
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            <SkeletonCard />
            <SkeletonCard />
          </div>
        ) : semanticResults !== null ? (
          semanticResults.length === 0 ? (
            <EmptyState
              icon={<ScanSearch className="h-6 w-6" />}
              title="No semantically similar screenshots matched"
              description="Scan and index screenshots first, or broaden your query terms."
              action={
                <Link to={ROUTES.SCAN}>
                  <Button variant="primary" size="sm">
                    Scan My Screenshots
                  </Button>
                </Link>
              }
            />
          ) : (
            <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
              {semanticResults.map((shot) => (
                <Card key={shot.id} padding="sm" className="flex flex-col justify-between gap-3">
                  <div className="space-y-3">
                    <ProtectedScreenshotThumb
                      screenshotId={shot.id}
                      alt={shot.extracted_title || shot.file_name}
                      className="h-40 w-full rounded-xl border border-midnight-border"
                    />
                    <div className="space-y-1.5 px-1">
                      <div className="flex items-center justify-between gap-2">
                        <CategoryBadge category={shot.category || 'Other'} />
                        {typeof shot.similarity_score === 'number' ? (
                          <Badge tone="success">
                            {Math.round(shot.similarity_score * 100)}% match
                          </Badge>
                        ) : null}
                      </div>
                      <Link
                        to={`/screenshots/${shot.id}`}
                        className="block truncate text-sm font-semibold text-white hover:text-gold-primary"
                      >
                        {shot.extracted_title || shot.file_name}
                      </Link>
                      <p className="whitespace-pre-line text-xs text-slate-muted">
                        {shot.summary || shot.ocr_text || 'Indexed screenshot'}
                      </p>
                    </div>
                  </div>

                  <div className="flex items-center gap-2 border-t border-midnight-border pt-2.5">
                    <div className="flex-1">
                      <Select
                        aria-label={`Correct category for ${shot.file_name}`}
                        value={correctionCategory[shot.id] ?? shot.category}
                        onChange={(e) =>
                          setCorrectionCategory((prev) => ({
                            ...prev,
                            [shot.id]: e.target.value,
                          }))
                        }
                        options={SCREENSHOT_CATEGORIES.map((c) => ({ label: c, value: c }))}
                      />
                    </div>
                    <Button
                      variant="secondary"
                      size="sm"
                      onClick={() => void handleSubmitCorrection(shot.id)}
                    >
                      Save
                    </Button>
                  </div>
                </Card>
              ))}
            </div>
          )
        ) : null}
      </Card>

      {/* Section 2: OCR Classifier & Date Extraction Playground */}
      <div className="grid gap-6 lg:grid-cols-12">
        <Card padding="lg" className="space-y-4 lg:col-span-6">
          <SectionHeader
            eyebrow="Calibrated Classifier"
            title="Test Text Classification & Date Extraction"
            subtitle="Runs POST /api/v1/ai/classify-screenshot and POST /api/v1/ai/extract-dates on any OCR text."
          />

          <div className="flex flex-wrap gap-2">
            {SAMPLE_SNIPPETS.map((sample) => (
              <button
                key={sample.label}
                type="button"
                onClick={() => setOcrInput(sample.text)}
                className="rounded-full border border-midnight-border bg-midnight-secondary px-3 py-1 text-xs text-slate-muted hover:border-gold-primary/50 hover:text-gold-primary cursor-pointer"
              >
                Sample: {sample.label}
              </button>
            ))}
          </div>

          <form onSubmit={handleRunNlpPipeline} className="space-y-4">
            <Textarea
              label="Input OCR / Screenshot Text"
              rows={5}
              value={ocrInput}
              onChange={(e) => setOcrInput(e.target.value)}
              placeholder="Paste ticket text, bill invoice text, recipe snippet, or study notes..."
              required
            />
            <div className="flex justify-end">
              <Button
                type="submit"
                variant="primary"
                size="md"
                leftIcon={<Send className="h-4 w-4" />}
                isLoading={runningNlp}
                disabled={!ocrInput.trim()}
              >
                Analyze Text
              </Button>
            </div>
          </form>
        </Card>

        <Card padding="lg" className="space-y-4 lg:col-span-6">
          <SectionHeader eyebrow="Output" title="Model Prediction & Extracted Entities" />

          {nlpError ? (
            <div className="flex items-center justify-between gap-3 rounded-2xl border border-danger/45 bg-danger/10 p-4 text-xs text-white">
              <span>{nlpError}</span>
              <Button variant="secondary" size="sm" onClick={() => void handleRunNlpPipeline()}>
                Retry
              </Button>
            </div>
          ) : !classifyResult && !datesResult ? (
            <EmptyState
              icon={<Sparkles className="h-6 w-6" />}
              title="Ready for input"
              description="Submit text or click one of the sample inputs to inspect the calibrated TF-IDF category prediction, confidence score, and extracted dates."
            />
          ) : (
            <div className="space-y-4">
              {classifyResult ? (
                <div className="rounded-2xl border border-midnight-border bg-midnight-secondary p-4 space-y-3">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <CategoryBadge category={classifyResult.category ?? 'Other'} />
                    <Badge tone="success">
                      {Math.round((classifyResult.confidence ?? 0) * 100)}% calibrated confidence
                    </Badge>
                  </div>
                  {(classifyResult.reasons ?? []).map((reason) => (
                    <p key={reason} className="text-xs text-slate-muted">
                      • {reason}
                    </p>
                  ))}
                  {classifyResult.alternatives && classifyResult.alternatives.length > 0 ? (
                    <div className="flex flex-wrap items-center gap-2 pt-1 text-xs">
                      <span className="text-slate-dim">Alternatives:</span>
                      {classifyResult.alternatives.map((alt) => (
                        <Badge key={alt.category} tone="slate">
                          {alt.category} ({Math.round(alt.confidence * 100)}%)
                        </Badge>
                      ))}
                    </div>
                  ) : null}
                </div>
              ) : null}

              {datesResult ? (
                <div className="rounded-2xl border border-midnight-border bg-midnight-secondary p-4 space-y-2">
                  <p className="inline-flex items-center gap-1.5 text-xs font-semibold text-white">
                    <CalendarClock className="h-4 w-4 text-gold-primary" />
                    Extracted Temporal Entities
                  </p>
                  <div className="flex flex-wrap gap-2 text-xs">
                    <Badge tone={datesResult.primary_date ? 'gold' : 'slate'}>
                      Primary Date: {datesResult.primary_date || 'None detected'}
                    </Badge>
                    {datesResult.primary_time ? (
                      <Badge tone="info">Time: {datesResult.primary_time}</Badge>
                    ) : null}
                  </div>
                </div>
              ) : null}
            </div>
          )}
        </Card>
      </div>

      {/* Live Image Inspection Preview */}
      {imageAnalysis ? (
        <Card elevated padding="lg" className="space-y-3 border-gold-primary/40">
          <div className="flex items-center justify-between">
            <div className="flex items-center gap-2 text-sm font-semibold text-white">
              <CheckCircle2 className="h-4.5 w-4.5 text-success" />
              <span>Live AI Screenshot Inspection Result</span>
            </div>
            <Button variant="ghost" size="sm" onClick={() => setImageAnalysis(null)}>
              Clear
            </Button>
          </div>
          <div className="flex flex-wrap gap-2">
            <CategoryBadge category={String(imageAnalysis.category ?? 'Other')} />
            <Badge tone="gold">
              Confidence: {Math.round(Number(imageAnalysis.confidence ?? 0) * 100)}%
            </Badge>
            {imageAnalysis.extracted_date ? (
              <Badge tone="info">Date: {String(imageAnalysis.extracted_date)}</Badge>
            ) : null}
          </div>
          {imageAnalysis.summary ? (
            <p className="whitespace-pre-line text-sm text-white">{String(imageAnalysis.summary)}</p>
          ) : null}
          {imageAnalysis.ocr_text ? (
            <pre className="max-h-40 overflow-auto whitespace-pre-wrap rounded-xl border border-midnight-border bg-midnight-bg p-3 text-xs text-slate-muted">
              {String(imageAnalysis.ocr_text)}
            </pre>
          ) : null}
        </Card>
      ) : null}
    </div>
  )
}
