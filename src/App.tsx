import { useCallback, useEffect, useMemo, useState } from 'react'
import AddSentence from './components/AddSentence'
import SourcePolicy from './components/SourcePolicy'
import StudyCard, { StudyItem } from './components/StudyCard'
import { api } from './lib/api'
import { Capacitor } from '@capacitor/core'

const dayText = new Intl.DateTimeFormat('ko-KR', { month: 'long', day: 'numeric', weekday: 'short' }).format(new Date())

// Capacitor plugin type for DailyEnglishPlugin
interface DailyEnglishPlugin {
  getCurrentItem(): Promise<StudyItem>
  refreshNow(): Promise<StudyItem>
  openApp(): Promise<void>
  setAsWallpaper(): Promise<void>
  isWallpaperActive(): Promise<{ active: boolean }>
}

const getPlugin = async (): Promise<DailyEnglishPlugin | null> => {
  if (!Capacitor.isNativePlatform()) return null
  try {
    const { DailyEnglishPlugin } = await import('@capacitor/core')
    return (window as any).DailyEnglishPlugin || null
  } catch {
    return null
  }
}

export default function App() {
  const [items, setItems] = useState<StudyItem[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [lockNotice, setLockNotice] = useState('')
  const [showSettings, setShowSettings] = useState(false)
  const [isWallpaperActive, setIsWallpaperActive] = useState(false)

  const load = useCallback(async () => {
    try {
      setError('')
      const response = await api('items')
      if (!response.ok) throw new Error('불러오기 실패')
      setItems(await response.json())
    } catch {
      setError('학습 문장을 불러오지 못했어요. 잠시 후 다시 시도해 주세요.')
    } finally {
      setLoading(false)
    }
  }, [])

  const checkWallpaperStatus = useCallback(async () => {
    if (!Capacitor.isNativePlatform()) return
    try {
      const plugin = await getPlugin()
      if (plugin) {
        const result = await plugin.isWallpaperActive()
        setIsWallpaperActive(result.active)
      }
    } catch {
      // Plugin not available
    }
  }, [])

  useEffect(() => {
    load()
    checkWallpaperStatus()
  }, [load, checkWallpaperStatus])

  const updateItem = async (id: number, action: 'save' | 'learn') => {
    try {
      const response = await api(`items/${id}/${action}`, { method: 'PATCH' })
      if (!response.ok) throw new Error('update failed')
      const updated: StudyItem = await response.json()
      setItems((current) => current.map((item) => item.id === id ? updated : item))
    } catch { setError('변경 내용을 저장하지 못했어요.') }
  }

  const refreshForLatestUse = async () => {
    try {
      setError('')
      const response = await api('items/refresh', { method: 'PATCH' })
      if (!response.ok) throw new Error('refresh failed')
      setItems(await response.json())
    } catch {
      setError('최신성 기준을 갱신하지 못했어요. 잠시 후 다시 시도해 주세요.')
    }
  }

  const addItem = async (english: string, korean: string, category: string, word: string, meaning: string, exampleSentence: string) => {
    try {
      const response = await api('items', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ english, korean, category, word, meaning, example_sentence: exampleSentence }) })
      if (!response.ok) throw new Error('create failed')
      const created: StudyItem = await response.json()
      setItems((current) => [created, ...current])
    } catch { setError('새 문장을 저장하지 못했어요.') }
  }

  const setAsWallpaper = async () => {
    try {
      const plugin = await getPlugin()
      if (!plugin) throw new Error('Plugin not available')
      await plugin.setAsWallpaper()
      setLockNotice('라이브 월페이퍼 설정 화면이 열렸어요. "하루 한 문장"을 선택해 주세요.')
      setTimeout(checkWallpaperStatus, 2000)
    } catch {
      setLockNotice('라이브 월페이퍼 설정을 열 수 없어요. 앱에서 직접 설정해 주세요.')
    }
  }

  const refreshWallpaper = async () => {
    try {
      const plugin = await getPlugin()
      if (!plugin) throw new Error('Plugin not available')
      await plugin.refreshNow()
      setLockNotice('잠금화면 문장이 새로고침되었어요.')
    } catch {
      setLockNotice('새로고침에 실패했어요.')
    }
  }

  const completed = useMemo(() => items.filter((item) => item.learned_on).length, [items])
  const daily = items[0]
  const reviewedAt = daily?.reviewed_at ? new Intl.DateTimeFormat('ko-KR', { year: 'numeric', month: 'long', day: 'numeric' }).format(new Date(daily.reviewed_at)) : ''

  return <main className="app-shell">
    <header className="topbar">
      <div className="brand-mark">a</div>
      <div>
        <p className="eyebrow">영어 습관 위젯</p>
        <h1>하루 한 문장</h1>
      </div>
      <span className="streak">🔥 {completed}일</span>
    </header>

    <section className="welcome">
      <p>{dayText}</p>
      <h2>오늘도 가볍게,<br />영어 한 문장.</h2>
      <div className="progress-row">
        <span>오늘의 학습</span>
        <strong>{completed} / {Math.max(items.length, 1)}</strong>
      </div>
      <div className="progress-track">
        <i style={{ width: `${Math.min(100, completed / Math.max(items.length, 1) * 100)}%` }} />
      </div>
    </section>

    {error && <div className="notice" role="alert">{error}<button onClick={load}>다시 불러오기</button></div>}

    {loading ? (
      <section className="state-box">오늘의 단어를 준비하고 있어요…</section>
    ) : daily ? (
      <section>
        <div className="section-heading">
          <h2>오늘의 실전 표현</h2>
          <span>REAL ENGLISH</span>
        </div>
        <aside className="selection-note">
          <strong>최신 미국식 표현 기준</strong>
          <p>오래된 단어 목록만 따르지 않고, 최근 미국 매체·대화·온라인 문화에서 실제로 쓰이는지와 지금도 자연스러운지 함께 확인해 골라요. 유행어는 쓰임이 넓고 오래 갈 가능성이 있을 때만 넣어요.</p>
          <button className="refresh-expressions" onClick={refreshForLatestUse}>최신성 기준으로 다시 선별</button>
        </aside>
        <p className="learning-note">
          <b>영화가 어려운 이유</b> 단어 뜻보다 자주 붙어 쓰는 표현·줄임말·상황별 뉘앙스가 많기 때문이에요. 이 카드는 미국 일상 대화에서 쓰는 뜻과 대표 문장을 함께 익히는 방식이에요.
        </p>
        <StudyCard item={daily} onSave={(id) => updateItem(id, 'save')} onLearn={(id) => updateItem(id, 'learn')} />
        <SourcePolicy reviewedAt={reviewedAt} />
      </section>
    ) : (
      <section className="state-box">아직 단어가 없어요. 첫 단어를 추가해 보세요.</section>
    )}

    <AddSentence onAdd={addItem} />

    <section className="saved-section">
      <div className="section-heading">
        <h2>저장한 단어</h2>
        <span>{items.filter((item) => item.is_saved).length}개</span>
      </div>
      <div className="mini-list">
        {items.filter((item) => item.is_saved).slice(0, 3).map((item) => (
          <article className="saved-word-card" key={item.id}>
            <div>
              <b>♥</b>
              <strong>{item.word || '핵심 단어'}</strong>
              <span><em>뜻</em>{item.meaning || '뜻을 준비하고 있어요.'}</span>
            </div>
            <p><em>대표 문장</em>{item.example_sentence || item.english}</p>
          </article>
        ))}
        {!items.some((item) => item.is_saved) && <p className="empty-text">저장한 단어가 아직 없어요.</p>}
      </div>
    </section>

    <section className="settings-section" style={{ display: showSettings ? 'block' : 'none' }}>
      <div className="section-heading">
        <h2>설정</h2>
        <span>SETTINGS</span>
      </div>
      <div className="settings-card">
        <div className="setting-item">
          <div className="setting-info">
            <strong>🎨 라이브 월페이퍼</strong>
            <p>잠금화면과 홈화면에 매일 새로운 영어 문장 표시</p>
          </div>
          <button className={isWallpaperActive ? 'active' : ''} onClick={setAsWallpaper}>
            {isWallpaperActive ? '설정됨 ✓' : '잠금화면에 설정'}
          </button>
        </div>
        <div className="setting-item">
          <div className="setting-info">
            <strong>🔄 지금 새로고침</strong>
            <p>잠금화면 문장을 즉시 새로운 것으로 변경</p>
          </div>
          <button onClick={refreshWallpaper}>새로고침</button>
        </div>
        <div className="setting-item">
          <div className="setting-info">
            <strong>📱 앱 정보</strong>
            <p>버전 1.0.0 · 하루 한 문장</p>
          </div>
        </div>
      </div>
      {lockNotice && <small className="setting-notice">{lockNotice}</small>}
    </section>

    <nav className="bottom-nav" aria-label="주요 메뉴">
      <button className="selected"><span>⌂</span>오늘</button>
      <button><span>▤</span>문장</button>
      <button><span>◷</span>기록</button>
      <button onClick={() => setShowSettings(!showSettings)}><span>⚙</span>설정</button>
    </nav>
  </main>
}