import { useState } from 'react'

type Props = {
  sentence: string
  translation: string
}

export default function SpeakingPractice({ sentence, translation }: Props) {
  const [played, setPlayed] = useState(false)
  const speak = () => {
    try {
      if (!('speechSynthesis' in window)) return
      window.speechSynthesis.cancel()
      const utterance = new SpeechSynthesisUtterance(sentence)
      utterance.lang = 'en-US'
      utterance.rate = 0.82
      window.speechSynthesis.speak(utterance)
      setPlayed(true)
    } catch {
      setPlayed(false)
    }
  }

  return (
    <section className="speaking-practice" aria-label="영어 말하기 연습">
      <div className="section-heading">
        <h2>따라 말하기</h2>
        <span>SPEAKING</span>
      </div>
      <div className="speaking-box">
        <p className="speaking-guide">아래 문장을 듣고, 짧은 구간씩 천천히 따라 말해 보세요.</p>
        <p className="speaking-sentence">{sentence}</p>
        <p className="speaking-translation">{translation}</p>
        <div className="speaking-actions">
          <button className="listen-button" onClick={speak}>▷ 문장 듣기</button>
          <span>{played ? '천천히 한 번 더 따라 말해 보세요.' : '듣기 버튼으로 발음을 확인해 보세요.'}</span>
        </div>
      </div>
      <p className="speaking-tip"><b>말하기 팁</b> 한 문장을 2~3번 소리 내어 말한 뒤, 뜻을 보지 않고 다시 말해 보세요.</p>
    </section>
  )
}
