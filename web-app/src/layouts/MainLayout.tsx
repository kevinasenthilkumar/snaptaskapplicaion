import { Outlet } from 'react-router-dom'
import { BrandMark } from '@/components/BrandMark'
import { StatusPill } from '@/components/StatusPill'
import { ENV } from '@/utilities/env'
import { Server } from 'lucide-react'

export function MainLayout() {
  return (
    <div className="flex min-h-screen flex-col bg-midnight-bg text-white">
      <header className="border-b border-midnight-border bg-midnight-secondary/80 backdrop-blur">
        <div className="mx-auto flex max-w-5xl items-center justify-between px-6 py-4">
          <BrandMark />
          <StatusPill
            tone="slate"
            icon={<Server className="h-3.5 w-3.5 text-gold-primary" />}
            label={ENV.API_BASE_URL}
          />
        </div>
      </header>

      <main className="mx-auto flex w-full max-w-5xl flex-1 flex-col px-6 py-10">
        <Outlet />
      </main>
    </div>
  )
}
