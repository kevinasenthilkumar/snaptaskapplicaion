import { useEffect, useState } from 'react'
import { ImageOff } from 'lucide-react'
import { cn } from '@/utilities/cn'
import { fetchProtectedMediaBlobUrl } from '@/utilities/media'

export interface ProtectedScreenshotThumbProps {
  screenshotId: number
  alt: string
  className?: string
}

interface ThumbLoadState {
  screenshotId: number
  blobUrl: string | null
  failed: boolean
}

/**
 * Loads an authenticated local screenshot thumbnail strictly from browser IndexedDB
 * (FileSystemFileHandle / local Blob) and revokes the Object URL automatically on unmount.
 */
export function ProtectedScreenshotThumb({
  screenshotId,
  alt,
  className,
}: ProtectedScreenshotThumbProps) {
  const [state, setState] = useState<ThumbLoadState>({
    screenshotId,
    blobUrl: null,
    failed: false,
  })

  useEffect(() => {
    let active = true
    let createdUrl: string | null = null

    fetchProtectedMediaBlobUrl(screenshotId)
      .then((url) => {
        if (!active) {
          URL.revokeObjectURL(url)
          return
        }
        createdUrl = url
        setState({ screenshotId, blobUrl: url, failed: false })
      })
      .catch(() => {
        if (active) {
          setState({ screenshotId, blobUrl: null, failed: true })
        }
      })

    return () => {
      active = false
      if (createdUrl) {
        URL.revokeObjectURL(createdUrl)
      }
    }
  }, [screenshotId])

  const isCurrent = state.screenshotId === screenshotId
  const blobUrl = isCurrent ? state.blobUrl : null
  const failed = isCurrent ? state.failed : false

  if (failed) {
    return (
      <div
        className={cn(
          'flex items-center justify-center bg-midnight-elevated text-slate-dim',
          className
        )}
      >
        <ImageOff className="h-5 w-5" />
      </div>
    )
  }

  if (!blobUrl) {
    return <div className={cn('animate-pulse bg-midnight-elevated', className)} />
  }

  return <img src={blobUrl} alt={alt} className={cn('object-cover', className)} loading="lazy" />
}
