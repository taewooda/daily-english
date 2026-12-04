import { FormEvent, useState } from 'react'
type Props = {
  onAdd: (english: string, korean: string, category: string, word: string, meaning: string, exampleSentence: string) => Promise<void>
}
export default function AddSentence({ onAdd }: Props) {
  const [english, setEnglish] = useState('')
  const [korean, setKorean] = useState('')
  const [word, setWord] = useState('')
  const [meaning, setMeaning] = useState('')
  const [exampleSentence, setExampleSentence] = useState('')
  const [category, setCategory] = useState('나의 문장')
  const [error, setError] = useState('')
  const [open, setOpen] = useState(false)
  const submit = async (event: FormEvent) => {
    event.preventDefault()
    if (english.trim().length < 2 || korean.trim().length < 2 || word.trim().length < 1 || meaning.trim().length < 1 || exampleSentence.trim().length < 2) {
      setError('문장, 단어, 뜻, 대표 문장을 모두 입력해 주세요.')
      return
    }
    setError('')
    await onAdd(english, korean, category, word, meaning, exampleSentence)
    setEnglish('')
    setKorean('')
    setWord('')
    setMeaning('')
    setExampleSentence('')
    setCategory('나의 문장')
    setOpen(false)
  }
  return (
    <section className="add-section" aria-label="나만의 단어와 문장 추가">
      <button className="add-toggle" onClick={() => setOpen(!open)}>{open ? '작성 닫기' : '+ 나만의 단어 추가'}</button>
      {open && <form className="sentence-form" onSubmit={submit}>
        <label>핵심 단어<input value={word} onChange={(e) => setWord(e.target.value)} placeholder="예: practice" /></label>
        <label>단어 뜻<input value={meaning} onChange={(e) => setMeaning(e.target.value)} placeholder="예: 연습하다" /></label>
        <label>대표 문장<input value={exampleSentence} onChange={(e) => setExampleSentence(e.target.value)} placeholder="예: Practice makes progress." /></label>
        <label>학습 문장<input value={english} onChange={(e) => setEnglish(e.target.value)} placeholder="예: I practice English every day." /></label>
        <label>문장 뜻<input value={korean} onChange={(e) => setKorean(e.target.value)} placeholder="예: 나는 매일 영어를 연습해." /></label>
        <label>분류<select value={category} onChange={(e) => setCategory(e.target.value)}><option>나의 문장</option><option>회화</option><option>여행</option><option>동기부여</option></select></label>
        {error && <p className="form-error">{error}</p>}
        <button className="submit-button" type="submit">단어와 문장 저장하기</button>
      </form>}
    </section>
  )
}
