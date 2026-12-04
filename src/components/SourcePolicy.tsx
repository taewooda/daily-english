import { useEffect, useState } from 'react'
import { api } from '../lib/api'

type CurationSource = {
  id: number
  source_name: string
  source_type: string
  description: string
  access_note: string
  reviewed_at: string
}

type SourcePolicyProps = { reviewedAt: string }

export default function SourcePolicy({ reviewedAt }: SourcePolicyProps) {
  const [sources, setSources] = useState<CurationSource[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  useEffect(() => {
    const loadSources = async () => {
      try {
        const response = await api('curation-sources')
        if (!response.ok) throw new Error('sources failed')
        setSources(await response.json())
      } catch {
        setError('큐레이션 출처를 불러오지 못했어요.')
      } finally {
        setLoading(false)
      }
    }
    loadSources()
  }, [])

  return <section className="source-policy" aria-label="최신 미국식 표현 큐레이션 출처">
    <div className="section-heading"><h2>실전 표현 출처</h2><span>CURATION</span></div>
    <div className="source-policy-card">
      <p className="source-intro">영화·SNS·최근 표현 후보를 별도 큐레이션 목록에서 불러와 검토해요. 출처와 선별 원칙을 직접 확인할 수 있어요.</p>
      {loading && <p className="source-state">출처 목록을 불러오는 중이에요…</p>}
      {error && <p className="source-state" role="alert">{error}</p>}
      {!loading && !error && <ul className="source-list">{sources.map((source) => <li key={source.id}>
        <div><b>{source.source_name}</b><span>{source.source_type}</span></div>
        <p>{source.description}</p><small>{source.access_note}</small>
      </li>)}</ul>}
      <p className="source-footnote"><b>선별 원칙:</b> 단순히 새로 보이는 표현이 아니라, 미국 일상에서 다시 쓸 수 있고 뜻과 맥락을 설명할 수 있는 항목만 카드 후보로 남겨요.</p>
      <small>학습 기준 마지막 갱신: {reviewedAt || '준비 중'}</small>
    </div>
  </section>
}
