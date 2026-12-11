export type SearchIntent =
  | 'DOCUMENT_SEARCH'
  | 'VISUAL_SEARCH'
  | 'PEOPLE_PHOTO_SEARCH'
  | 'HYBRID_SEARCH'

export type DocumentTypeHint =
  | 'TRAIN_TICKET'
  | 'FLIGHT_TICKET'
  | 'EVENT_TICKET'
  | 'BILL'
  | 'RECEIPT'
  | 'TIMETABLE'
  | 'STUDY_NOTES'
  | 'PERSONAL_PHOTO'
  | 'NONE'

export const DOCUMENT_TYPE_LABELS: Record<DocumentTypeHint, string> = {
  TRAIN_TICKET: 'Train Ticket',
  FLIGHT_TICKET: 'Flight Boarding Pass',
  EVENT_TICKET: 'Event / Movie Ticket',
  BILL: 'Utility / Payment Bill',
  RECEIPT: 'Order Receipt',
  TIMETABLE: 'Timetable / Schedule',
  STUDY_NOTES: 'Study Notes',
  PERSONAL_PHOTO: 'Personal Photo',
  NONE: 'Photo',
}

export interface DateRangeConstraint {
  startMs?: number
  endMs?: number
  year?: number
  month?: number
  description?: string
}

export interface ParsedQuery {
  rawQuery: string
  normalizedQuery: string
  intent: SearchIntent
  documentType: DocumentTypeHint
  targetCategories: string[]
  coreKeywords: string[]
  expandedOcrTerms: string[]
  locations: string[]
  targetAmount: number | null
  dateConstraint: DateRangeConstraint | null
  visualSubjects: string[]
  requestedGroupSize: number | null
  needsDocumentText: boolean
  needsVisualContent: boolean
  semanticQueryText: string
  interpretedSummary: string
}

const STOP_WORDS = new Set([
  'find', 'show', 'pick', 'get', 'give', 'open', 'where', 'is', 'are', 'was', 'my',
  'the', 'a', 'an', 'of', 'for', 'me', 'please', 'from', 'with', 'that', 'this',
  'can', 'you', 'have', 'any', 'all', 'in', 'on', 'at', 'photo', 'photos', 'picture',
  'pictures', 'image', 'images', 'screenshot', 'screenshots', 'pic', 'pics', 'one',
])

const NUMBER_WORDS: Record<string, number> = {
  one: 1, two: 2, three: 3, four: 4, five: 5, six: 6, seven: 7, eight: 8,
  '1': 1, '2': 2, '3': 3, '4': 4, '5': 5, '6': 6, '7': 7, '8': 8,
}

const CITY_ALIASES: Record<string, string[]> = {
  bangalore: ['bangalore', 'bengaluru', 'sbc', 'ypr', 'blr'],
  bengaluru: ['bengaluru', 'bangalore', 'sbc', 'ypr', 'blr'],
  chennai: ['chennai', 'madras', 'mas', 'ms', 'maa'],
  mumbai: ['mumbai', 'bombay', 'csmt', 'bom', 'ltt'],
  delhi: ['delhi', 'new delhi', 'ndls', 'del'],
  'new delhi': ['new delhi', 'delhi', 'ndls', 'del'],
  hyderabad: ['hyderabad', 'secunderabad', 'hyd', 'sc'],
  kolkata: ['kolkata', 'calcutta', 'hwh', 'ccu'],
  pune: ['pune', 'pune jn'],
  kochi: ['kochi', 'cochin', 'ernakulam', 'ers', 'cok'],
  coimbatore: ['coimbatore', 'cbe'],
}

const MONTH_MAP: Record<string, number> = {
  january: 1, jan: 1, february: 2, feb: 2, march: 3, mar: 3,
  april: 4, apr: 4, may: 5, june: 6, jun: 6,
  july: 7, jul: 7, august: 8, aug: 8, september: 9, sep: 9, sept: 9,
  october: 10, oct: 10, november: 11, nov: 11, december: 12, dec: 12,
}

const KNOWN_CITIES = [
  'bangalore', 'bengaluru', 'chennai', 'mumbai', 'delhi', 'new delhi',
  'hyderabad', 'kolkata', 'pune', 'kochi', 'coimbatore', 'madurai',
  'mysuru', 'mysore', 'jaipur', 'ahmedabad', 'goa', 'trivandrum',
]

export function extractPrimaryAmount(text: string): number | null {
  if (!text) return null
  const currencyMatch = /(?:₹|rs\.?|inr|\$)\s*([0-9]+(?:,[0-9]{2,3})*(?:\.[0-9]{1,2})?)/i.exec(text)
  const trailingMatch = /([0-9]+(?:,[0-9]{2,3})*(?:\.[0-9]{1,2})?)\s*(?:rupees|rs\.?|inr)/i.exec(text)
  const raw = currencyMatch?.[1] ?? trailingMatch?.[1]
  if (!raw) return null
  const num = Number(raw.replace(/,/g, ''))
  return Number.isFinite(num) ? num : null
}

export function extractLocationFromOcr(text: string): string | null {
  if (!text) return null
  const lower = text.toLowerCase()
  for (const city of KNOWN_CITIES) {
    const regex = new RegExp(`\\b${escapeRegExp(city)}\\b`, 'i')
    if (regex.test(lower)) {
      return city.replace(/\b\w/g, (c) => c.toUpperCase())
    }
  }
  const routeMatch = /\b(?:to|destination|arrival|city)\s*[:-]?\s*([A-Za-z][A-Za-z ]{2,22})\b/i.exec(text)
  return routeMatch?.[1]?.trim() || null
}

function escapeRegExp(str: string): string {
  return str.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')
}

function containsAny(text: string, needles: string[]): boolean {
  return needles.some((n) => text.includes(n))
}

function extractGroupSize(lower: string): number | null {
  const friendsRegex =
    /\bwith\s+(one|two|three|four|five|six|[1-6])\s+(?:of\s+)?(?:my\s+)?(?:friends?|buddies|pals|colleagues|classmates)\b/i
  const fm = friendsRegex.exec(lower)
  if (fm) {
    const n = NUMBER_WORDS[fm[1]]
    if (n) return n + 1
  }
  const peopleRegex = /\b(one|two|three|four|five|six|[1-6])\s+(?:people|persons|friends|guys|girls)\b/i
  const pm = peopleRegex.exec(lower)
  if (pm) {
    const n = NUMBER_WORDS[pm[1]]
    if (n) return n
  }
  if (containsAny(lower, ['both of us', 'couple photo', 'me and my friend'])) return 2
  if (containsAny(lower, ['group photo', 'gang', 'squad'])) return 3
  return null
}

function detectPetSubject(lower: string): string | null {
  if (containsAny(lower, ['dog', 'puppy', 'puppies', 'pup', 'hound', 'golden retriever', 'labrador'])) {
    return 'dog puppy pet canine'
  }
  if (containsAny(lower, ['cat', 'kitten', 'kitty', 'feline'])) {
    return 'cat kitten pet'
  }
  if (containsAny(lower, ['pet', 'animal'])) {
    return 'pet animal dog cat'
  }
  return null
}

function extractLocations(lower: string): string[] {
  const found = new Set<string>()
  for (const city of Object.keys(CITY_ALIASES)) {
    if (new RegExp(`\\b${escapeRegExp(city)}\\b`).test(lower)) {
      found.add(city)
    }
  }
  const prepRegex = /\b(?:to|from|in|at)\s+([a-z]{3,18})\b/g
  let m: RegExpExecArray | null
  while ((m = prepRegex.exec(lower)) !== null) {
    const cand = m[1]
    if (
      !STOP_WORDS.has(cand) &&
      !(cand in MONTH_MAP) &&
      !(cand in NUMBER_WORDS) &&
      !containsAny(cand, ['my', 'the', 'friend', 'friends', 'two', 'birthday', 'bill', 'ticket'])
    ) {
      if (
        CITY_ALIASES[cand] ||
        ((m[0].startsWith('to ') || m[0].startsWith('from ')) &&
          !['show', 'find', 'pick', 'open', 'scan', 'help', 'work', 'home', 'school', 'college'].includes(cand))
      ) {
        found.add(cand)
      }
    }
  }
  return Array.from(found)
}

function extractDateConstraint(lower: string, ref = new Date()): DateRangeConstraint | null {
  if (lower.includes('today')) {
    const start = new Date(ref.getFullYear(), ref.getMonth(), ref.getDate()).getTime()
    const end = start + 86_400_000 - 1
    return { startMs: start, endMs: end, year: ref.getFullYear(), month: ref.getMonth() + 1, description: 'Today' }
  }
  if (lower.includes('yesterday')) {
    const d = new Date(ref.getFullYear(), ref.getMonth(), ref.getDate() - 1)
    const start = d.getTime()
    return { startMs: start, endMs: start + 86_400_000 - 1, year: d.getFullYear(), month: d.getMonth() + 1, description: 'Yesterday' }
  }
  if (containsAny(lower, ['last week', 'past week'])) {
    const start = ref.getTime() - 7 * 86_400_000
    return { startMs: start, endMs: ref.getTime(), description: 'Last 7 days' }
  }
  if (lower.includes('this month')) {
    const start = new Date(ref.getFullYear(), ref.getMonth(), 1).getTime()
    const end = new Date(ref.getFullYear(), ref.getMonth() + 1, 0, 23, 59, 59, 999).getTime()
    return { startMs: start, endMs: end, year: ref.getFullYear(), month: ref.getMonth() + 1, description: 'This month' }
  }
  for (const [name, mNum] of Object.entries(MONTH_MAP)) {
    if (new RegExp(`\\b${name}\\b`).test(lower)) {
      const ymMatch = /\b(202[0-9])\b/.exec(lower)
      const targetYear = ymMatch ? Number(ymMatch[1]) : ref.getFullYear()
      const start = new Date(targetYear, mNum - 1, 1).getTime()
      const end = new Date(targetYear, mNum, 0, 23, 59, 59, 999).getTime()
      const titleName = name.charAt(0).toUpperCase() + name.slice(1)
      return { startMs: start, endMs: end, year: targetYear, month: mNum, description: `${titleName} ${targetYear}` }
    }
  }
  const yr = /\b(202[0-9])\b/.exec(lower)
  if (yr) {
    return { year: Number(yr[1]), description: `Year ${yr[1]}` }
  }
  return null
}

export function parseNaturalLanguageQuery(rawQuery: string, refDate = new Date()): ParsedQuery {
  const trimmed = rawQuery.trim()
  const lower = trimmed
    .toLowerCase()
    .replace(/[^a-z0-9₹$\s.\-/]/g, ' ')
    .replace(/\s+/g, ' ')
    .trim()

  let docType: DocumentTypeHint = 'NONE'
  const targetCategories = new Set<string>()
  const expandedTerms = new Set<string>()
  const visualSubjects = new Set<string>()

  if (containsAny(lower, ['train', 'railway', 'irctc', 'pnr', 'rail', 'berth', 'coach', 'journey ticket', 'express'])) {
    docType = 'TRAIN_TICKET'
    targetCategories.add('Tickets')
    targetCategories.add('Travel')
    ;['train', 'railway', 'irctc', 'pnr', 'ticket', 'reservation', 'coach', 'berth', 'passenger', 'departure', 'arrival', 'booking'].forEach((t) =>
      expandedTerms.add(t)
    )
    visualSubjects.add('train ticket or railway reservation pass')
  } else if (containsAny(lower, ['flight', 'boarding pass', 'airline', 'airport', 'indigo', 'air india', 'spicejet'])) {
    docType = 'FLIGHT_TICKET'
    targetCategories.add('Tickets')
    targetCategories.add('Travel')
    ;['flight', 'boarding', 'airline', 'gate', 'seat', 'pnr', 'airport'].forEach((t) => expandedTerms.add(t))
    visualSubjects.add('flight boarding pass or airline ticket')
  } else if (containsAny(lower, ['ticket', 'booking', 'reservation', 'concert', 'movie', 'bus pass', 'pass'])) {
    docType = 'EVENT_TICKET'
    targetCategories.add('Tickets')
    targetCategories.add('Travel')
    ;['ticket', 'booking', 'reservation', 'confirmation', 'seat', 'gate', 'qr', 'pass'].forEach((t) =>
      expandedTerms.add(t)
    )
    visualSubjects.add('ticket or booking confirmation')
  } else if (containsAny(lower, ['electricity', 'power bill', 'water bill', 'gas bill', 'broadband', 'wifi bill', 'utility', 'bescom', 'tneb', 'bill', 'upi', 'payment', 'invoice', 'due'])) {
    docType = 'BILL'
    targetCategories.add('Bills & Payments')
    targetCategories.add('Receipts & Orders')
    ;['bill', 'payment', 'amount', 'due', 'paid', 'electricity', 'kwh', 'consumer', 'account', 'invoice', 'upi', 'total'].forEach((t) =>
      expandedTerms.add(t)
    )
    visualSubjects.add('utility bill or payment invoice')
  } else if (containsAny(lower, ['receipt', 'order', 'swiggy', 'zomato', 'amazon', 'flipkart', 'delivered', 'tax invoice'])) {
    docType = 'RECEIPT'
    targetCategories.add('Receipts & Orders')
    targetCategories.add('Shopping')
    targetCategories.add('Food & Recipes')
    ;['receipt', 'order', 'invoice', 'subtotal', 'total', 'delivered', 'paid'].forEach((t) =>
      expandedTerms.add(t)
    )
  } else if (containsAny(lower, ['timetable', 'time table', 'schedule', 'class schedule', 'exam schedule', 'syllabus', 'college', 'semester', 'lecture'])) {
    docType = 'TIMETABLE'
    targetCategories.add('Study & Notes')
    ;['timetable', 'schedule', 'monday', 'tuesday', 'wednesday', 'thursday', 'friday', 'period', 'subject', 'lab', 'college', 'semester', 'exam', 'room'].forEach((t) =>
      expandedTerms.add(t)
    )
    visualSubjects.add('college timetable grid or weekly class schedule')
  } else if (containsAny(lower, ['notes', 'assignment', 'study', 'whiteboard', 'notebook', 'handwritten', 'formula', 'diagram'])) {
    docType = 'STUDY_NOTES'
    targetCategories.add('Study & Notes')
    ;['notes', 'chapter', 'lecture', 'assignment', 'diagram', 'whiteboard', 'definition'].forEach((t) =>
      expandedTerms.add(t)
    )
    visualSubjects.add('study notes or whiteboard')
  }

  const requestedGroupSize = extractGroupSize(lower)
  const mentionsFriendsOrPeople =
    requestedGroupSize !== null ||
    containsAny(lower, ['friend', 'friends', 'group', 'selfie', 'portrait', 'family', 'team', 'people', 'person', 'my photo', 'us', 'everyone', 'classmate', 'buddy'])

  if (mentionsFriendsOrPeople) {
    visualSubjects.add('people')
    if (requestedGroupSize !== null && requestedGroupSize >= 2) {
      visualSubjects.add('group of friends smiling together')
    } else {
      visualSubjects.add('person portrait or friends')
    }
  }

  const petSubject = detectPetSubject(lower)
  if (petSubject) {
    visualSubjects.add(petSubject)
    expandedTerms.add(petSubject)
  }

  if (containsAny(lower, ['birthday', 'cake', 'party', 'celebration', 'candles', 'anniversary', 'wedding', 'festival', 'diwali'])) {
    visualSubjects.add('birthday party cake celebration')
    ;['birthday', 'happy birthday', 'cake', 'celebration', 'party'].forEach((t) => expandedTerms.add(t))
  }

  if (containsAny(lower, ['beach', 'mountain', 'vacation', 'trip', 'holiday', 'sunset', 'nature', 'scenery'])) {
    visualSubjects.add('travel landscape scenery outdoors')
    targetCategories.add('Travel')
  }

  if (containsAny(lower, ['food', 'dinner', 'lunch', 'breakfast', 'biryani', 'pizza', 'coffee', 'dish', 'recipe', 'restaurant'])) {
    visualSubjects.add('food meal plate dish')
    targetCategories.add('Food & Recipes')
    ;['menu', 'recipe', 'dish', 'restaurant', 'cafe'].forEach((t) => expandedTerms.add(t))
  }

  const locations = extractLocations(lower)
  for (const loc of locations) {
    const aliases = CITY_ALIASES[loc]
    if (aliases) {
      aliases.forEach((a) => expandedTerms.add(a))
    } else {
      expandedTerms.add(loc)
    }
  }

  const fallbackAmtMatch = /\bfor\s+([0-9]{2,6}(?:\.[0-9]{1,2})?)\b/.exec(lower)
  const targetAmount =
    extractPrimaryAmount(lower) ?? (fallbackAmtMatch ? Number(fallbackAmtMatch[1]) : null)

  const dateConstraint = extractDateConstraint(lower, refDate)

  const coreKeywords = Array.from(
    new Set(
      lower
        .split(/\s+/)
        .filter((t) => t.length >= 2 && !STOP_WORDS.has(t))
    )
  )

  const finalDocType: DocumentTypeHint =
    docType === 'NONE' && (mentionsFriendsOrPeople || petSubject !== null || visualSubjects.size > 0)
      ? 'PERSONAL_PHOTO'
      : docType

  const needsDocumentText = docType !== 'NONE' && !mentionsFriendsOrPeople
  const needsVisualContent =
    mentionsFriendsOrPeople || petSubject !== null || visualSubjects.size > 0 || docType === 'NONE'

  const intent: SearchIntent = mentionsFriendsOrPeople
    ? 'PEOPLE_PHOTO_SEARCH'
    : docType !== 'NONE'
      ? 'DOCUMENT_SEARCH'
      : petSubject !== null || visualSubjects.size > 0 || containsAny(lower, ['photo', 'picture', 'pic'])
        ? 'VISUAL_SEARCH'
        : 'HYBRID_SEARCH'

  const semanticParts = [trimmed]
  if (docType === 'TRAIN_TICKET') semanticParts.push('railway reservation e-ticket IRCTC PNR passenger boarding')
  else if (docType === 'BILL') semanticParts.push('utility payment bill invoice amount statement')
  else if (docType === 'TIMETABLE') semanticParts.push('weekly class schedule timetable grid subjects hours')
  if (locations.length > 0) semanticParts.push(`location destination ${locations.join(' ')}`)
  if (visualSubjects.size > 0) semanticParts.push(`visual scene ${Array.from(visualSubjects).join(', ')}`)

  const summaryParts: string[] = [`Intent: ${intent.toLowerCase().replace(/_/g, ' ')}`]
  if (targetCategories.size > 0) summaryParts.push(`Category: ${Array.from(targetCategories).join(', ')}`)
  if (finalDocType !== 'NONE') summaryParts.push(`Type: ${DOCUMENT_TYPE_LABELS[finalDocType]}`)
  if (locations.length > 0) {
    summaryParts.push(
      `Location: ${locations.map((l) => l.charAt(0).toUpperCase() + l.slice(1)).join(', ')}`
    )
  }
  if (targetAmount !== null) summaryParts.push(`Amount: ${targetAmount}`)
  if (dateConstraint?.description) summaryParts.push(`Date: ${dateConstraint.description}`)
  if (requestedGroupSize !== null) {
    summaryParts.push(`Group size: ~${requestedGroupSize} people (approximate visual match)`)
  } else if (visualSubjects.size > 0 && docType === 'NONE') {
    summaryParts.push(`Visual subject: ${Array.from(visualSubjects)[0]}`)
  }

  return {
    rawQuery: trimmed,
    normalizedQuery: lower,
    intent,
    documentType: finalDocType,
    targetCategories: Array.from(targetCategories),
    coreKeywords,
    expandedOcrTerms: Array.from(expandedTerms),
    locations,
    targetAmount,
    dateConstraint,
    visualSubjects: Array.from(visualSubjects),
    requestedGroupSize,
    needsDocumentText,
    needsVisualContent,
    semanticQueryText: semanticParts.join(' ').trim(),
    interpretedSummary: summaryParts.join(' · '),
  }
}
