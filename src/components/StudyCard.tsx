export type StudyItem = {
  id: number
  english: string
  korean: string
  category: string
  is_saved: number
  learned_on: string | null
  word: string
  meaning: string
  example_sentence: string
  reviewed_at?: string | null
}
type Props = {
  item: StudyItem
  onSave: (id: number) => void
  onLearn: (id: number) => void
}
export default function StudyCard({ item, onSave, onLearn }: Props) {
  const learned = Boolean(item.learned_on)
  return (
    <article className="study-card">
      <div className="card-topline">
        <span className="tag">{item.category}</span>
        <button className={`icon-button ${item.is_saved ? 'active' : ''}`} onClick={() => onSave(item.id)} aria-label="문장 저장">
          {item.is_saved ? '♥' : '♡'}
        </button>
      </div>
      <div className="word-panel" aria-label="오늘의 핵심 표현">
        <div><span>미국식 핵심 표현</span><strong>{item.word || '핵심 단어'}</strong></div>
        <div><span>대화에서의 뜻</span><p>{item.meaning || '뜻을 준비하고 있어요.'}</p></div>
      </div>
      <p className="english">{item.english}</p>
      <p className="korean">{item.korean}</p>
      <div className="example-panel">
        <span>대표 문장</span>
        <p>{item.example_sentence || item.english}</p>
      </div>
      <div className="card-footer">
        <span className={learned ? 'done-label' : 'ready-label'}>{learned ? '✓ 오늘 학습 완료' : '오늘의 학습'}</span>
        <button className="learn-button" disabled={learned} onClick={() => onLearn(item.id)}>{learned ? '완료했어요' : '외웠어요'}</button>
      </div>
    </article>
  )
}
