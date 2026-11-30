import { useEffect, useState } from 'react'
import { request } from './api'

const difficultyLabels = {
  EASY: 'Foundation',
  MEDIUM: 'Growing',
  HARD: 'Challenge',
}

function shuffled(items) {
  const result = [...items]
  for (let index = result.length - 1; index > 0; index -= 1) {
    const swapIndex = Math.floor(Math.random() * (index + 1))
    ;[result[index], result[swapIndex]] = [result[swapIndex], result[index]]
  }
  return result
}

function LessonQuizPanel() {
  const [quizzes, setQuizzes] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [selectedQuiz, setSelectedQuiz] = useState(null)
  const [difficulty, setDifficulty] = useState('MEDIUM')
  const [questions, setQuestions] = useState([])
  const [answers, setAnswers] = useState({})
  const [startedAt, setStartedAt] = useState(0)
  const [result, setResult] = useState(null)
  const [submitting, setSubmitting] = useState(false)

  useEffect(() => {
    let cancelled = false
    request('/learning/lesson-quizzes')
      .then((data) => {
        if (!cancelled) setQuizzes(data)
      })
      .catch((loadError) => {
        if (!cancelled) setError(loadError.message)
      })
      .finally(() => {
        if (!cancelled) setLoading(false)
      })
    return () => { cancelled = true }
  }, [])

  const availableLevels = selectedQuiz
    ? Object.entries(selectedQuiz.questionPools).filter(([, pool]) => pool.length > 0)
    : []

  const openQuiz = (quiz) => {
    const firstAvailable = Object.entries(quiz.questionPools).find(([, pool]) => pool.length > 0)
    setSelectedQuiz(quiz)
    setDifficulty(firstAvailable?.[0] ?? 'MEDIUM')
    setResult(null)
    setQuestions([])
    setError('')
  }

  const startAttempt = () => {
    const pool = selectedQuiz?.questionPools?.[difficulty] ?? []
    if (pool.length === 0) {
      setError('This lesson quiz has no questions at the selected level yet.')
      return
    }

    const attempt = shuffled(pool).map((question) => ({
      ...question,
      options: shuffled(question.options),
    }))
    setQuestions(attempt)
    setAnswers(Object.fromEntries(attempt.map((question) => [question.id, ''])))
    setStartedAt(Date.now())
    setResult(null)
    setError('')
  }

  const submitAttempt = async (event) => {
    event.preventDefault()
    setSubmitting(true)
    setError('')
    const completionTimeSeconds = Math.max(0, Math.round((Date.now() - startedAt) / 1000))
    try {
      const response = await request('/learning/lesson-attempts', {
        method: 'POST',
        body: JSON.stringify({
          quizId: selectedQuiz.id,
          difficulty,
          completionTimeSeconds,
          answers,
        }),
      })
      setResult(response)
    } catch (submitError) {
      setError(submitError.message)
    } finally {
      setSubmitting(false)
    }
  }

  if (loading) {
    return <p className="practice-status" role="status">Loading lesson quizzes...</p>
  }

  if (error && quizzes.length === 0) {
    return (
      <section className="practice-page">
        <p className="eyebrow">LESSON PRACTICE</p>
        <h1>Practice your lessons</h1>
        <div className="alert alert-error" role="alert">{error}</div>
      </section>
    )
  }

  if (result) {
    return (
      <section className="practice-page">
        <p className="eyebrow">QUIZ COMPLETE</p>
        <h1>{selectedQuiz.lessonTitle}</h1>
        <article className="practice-result">
          <p className="practice-muted">{selectedQuiz.title} · {difficultyLabels[difficulty]}</p>
          <span className="practice-result-score">{result.scorePercent}%</span>
          <p>You got {result.correctCount} of {result.totalQuestions} questions correct.</p>
          <p>Completion time: {result.completionTimeSeconds} seconds.</p>
          <h2>Your score and completion time have been recorded for this lesson.</h2>
          <div className="practice-actions">
            <button type="button" className="button button-primary" onClick={startAttempt}>Try this level again</button>
            <button type="button" className="button button-quiet" onClick={() => { setSelectedQuiz(null); setResult(null); setError('') }}>
              Choose another lesson
            </button>
          </div>
        </article>
      </section>
    )
  }

  if (questions.length > 0) {
    return (
      <section className="practice-page">
        <div className="practice-heading">
          <div>
            <p className="eyebrow">{difficultyLabels[difficulty].toUpperCase()} LEVEL · {selectedQuiz.lessonTitle}</p>
            <h1>{selectedQuiz.title}</h1>
            <p className="practice-muted">Answer all {questions.length} questions. Skipped questions count as incorrect.</p>
          </div>
          <button type="button" className="button button-quiet" onClick={() => setQuestions([])}>Exit quiz</button>
        </div>
        {error && <div className="alert alert-error" role="alert">{error}</div>}
        <form className="practice-questions" onSubmit={submitAttempt}>
          {questions.map((question, index) => (
            <fieldset className="practice-question" key={question.id}>
              <legend><span>{index + 1}.</span> {question.text}</legend>
              <p className="practice-question-meta">{question.skillTag} · {question.gradeBand}</p>
              <div className="practice-options">
                {question.options.map((option) => (
                  <label key={option}>
                    <input
                      type="radio"
                      name={`answer-${question.id}`}
                      value={option}
                      checked={answers[question.id] === option}
                      onChange={() => setAnswers((current) => ({ ...current, [question.id]: option }))}
                    />
                    <span>{option}</span>
                  </label>
                ))}
                <label>
                  <input
                    type="radio"
                    name={`answer-${question.id}`}
                    value=""
                    checked={answers[question.id] === ''}
                    onChange={() => setAnswers((current) => ({ ...current, [question.id]: '' }))}
                  />
                  <span>Skip this question</span>
                </label>
              </div>
            </fieldset>
          ))}
          <button type="submit" className="button button-primary" disabled={submitting}>
            {submitting ? 'Submitting...' : 'Submit quiz'}
          </button>
        </form>
      </section>
    )
  }

  if (selectedQuiz) {
    return (
      <section className="practice-page">
        <p className="eyebrow">LESSON PRACTICE</p>
        <h1>{selectedQuiz.lessonTitle}</h1>
        <article className="practice-start-card">
          <h2>{selectedQuiz.title}</h2>
          <p>Choose a level to see the questions for this lesson quiz.</p>
          <div className="practice-actions" role="group" aria-label="Choose quiz level">
            {availableLevels.map(([level, pool]) => (
              <button
                type="button"
                key={level}
                className={`button ${difficulty === level ? 'button-secondary' : 'button-quiet'}`}
                aria-pressed={difficulty === level}
                onClick={() => setDifficulty(level)}
              >
                {difficultyLabels[level]} ({pool.length})
              </button>
            ))}
          </div>
          {availableLevels.length === 0 && <p className="practice-muted">No questions have been added to this quiz yet.</p>}
          {error && <div className="alert alert-error" role="alert">{error}</div>}
          <div className="practice-actions">
            <button type="button" className="button button-primary" disabled={availableLevels.length === 0} onClick={startAttempt}>
              Start {selectedQuiz.questionPools[difficulty]?.length ?? 0}-question quiz
            </button>
            <button type="button" className="button button-quiet" onClick={() => { setSelectedQuiz(null); setError('') }}>
              Back to lessons
            </button>
          </div>
        </article>
      </section>
    )
  }

  return (
    <section className="practice-page">
      <p className="eyebrow">LESSON PRACTICE</p>
      <h1>Practice your lessons</h1>
      <p className="practice-intro">Take a quiz linked to a lesson. Your score and completion time are saved with each attempt.</p>
      {error && <div className="alert alert-error" role="alert">{error}</div>}
      {quizzes.length === 0 ? (
        <p className="practice-muted">No lesson-linked quizzes are available right now.</p>
      ) : (
        <div className="practice-topic-grid">
          {quizzes.map((quiz) => (
            <article className="practice-topic-card" key={quiz.id}>
              <p className="eyebrow">{quiz.lessonTitle}</p>
              <h2>{quiz.title}</h2>
              <p>{Object.values(quiz.questionPools).reduce((total, pool) => total + pool.length, 0)} questions across all levels.</p>
              <button type="button" className="button button-secondary" onClick={() => openQuiz(quiz)}>
                Open lesson quiz
              </button>
            </article>
          ))}
        </div>
      )}
    </section>
  )
}

export default LessonQuizPanel
