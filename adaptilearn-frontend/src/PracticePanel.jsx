import { useEffect, useState } from 'react'
import { request } from './api'

const QUESTION_COUNT = 10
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

function PracticePanel() {
  const [quizzes, setQuizzes] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [selectedQuiz, setSelectedQuiz] = useState(null)
  const [attemptQuestions, setAttemptQuestions] = useState([])
  const [answers, setAnswers] = useState({})
  const [startedAt, setStartedAt] = useState(0)
  const [result, setResult] = useState(null)
  const [submitting, setSubmitting] = useState(false)

  useEffect(() => {
    let cancelled = false
    request('/learning/quizzes')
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

  const startAttempt = () => {
    const pool = selectedQuiz?.questionPools?.[selectedQuiz.currentDifficulty] ?? []
    if (pool.length < QUESTION_COUNT) {
      setError('This quiz does not have enough questions at the current level yet.')
      return
    }

    const questions = shuffled(pool).slice(0, QUESTION_COUNT).map((question) => ({
      ...question,
      options: shuffled(question.options),
    }))
    setAttemptQuestions(questions)
    setAnswers(Object.fromEntries(questions.map((question) => [question.id, ''])))
    setStartedAt(Date.now())
    setResult(null)
    setError('')
  }

  const submitAttempt = async (event) => {
    event.preventDefault()
    setSubmitting(true)
    setError('')
    try {
      const response = await request('/learning/attempts', {
        method: 'POST',
        body: JSON.stringify({
          quizId: selectedQuiz.id,
          difficulty: selectedQuiz.currentDifficulty,
          completionTimeSeconds: Math.max(0, Math.round((Date.now() - startedAt) / 1000)),
          answers,
        }),
      })
      const updatedQuiz = { ...selectedQuiz, currentDifficulty: response.nextDifficulty }
      setQuizzes((current) => current.map((quiz) => quiz.id === updatedQuiz.id ? updatedQuiz : quiz))
      setSelectedQuiz(updatedQuiz)
      setResult(response)
    } catch (submitError) {
      setError(submitError.message)
    } finally {
      setSubmitting(false)
    }
  }

  if (loading) {
    return <p className="practice-status" role="status">Loading your math quizzes...</p>
  }

  if (error && quizzes.length === 0) {
    return (
      <section className="practice-page">
        <p className="eyebrow">MATH PRACTICE</p>
        <h1>Practice at your pace</h1>
        <div className="alert alert-error" role="alert">{error}</div>
      </section>
    )
  }

  if (result) {
    const stayedAtBoundary = result.completedDifficulty === result.nextDifficulty &&
      ((result.scorePercent < 60 && result.completedDifficulty === 'EASY') ||
        (result.scorePercent > 80 && result.completedDifficulty === 'HARD'))
    let feedback = 'Your next quiz stays at the same level.'
    if (result.nextDifficulty !== result.completedDifficulty) {
      feedback = `Your next quiz moves to ${difficultyLabels[result.nextDifficulty]} difficulty.`
    } else if (stayedAtBoundary) {
      feedback = `You are at the ${difficultyLabels[result.nextDifficulty].toLowerCase()} end of this quiz, so your next quiz stays here.`
    }

    return (
      <section className="practice-page">
        <p className="eyebrow">QUIZ COMPLETE</p>
        <h1>{selectedQuiz.title}</h1>
        <article className="practice-result">
          <span className="practice-result-score">{result.scorePercent}%</span>
          <p>You got {result.correctCount} of {result.totalQuestions} questions correct.</p>
          <h2>{feedback}</h2>
          <p className="practice-muted">Scores below 60% move down a level. Scores above 80% move up. Scores from 60% through 80% stay at the same level.</p>
          <div className="practice-actions">
            <button type="button" className="button button-primary" onClick={startAttempt}>
              Try {difficultyLabels[result.nextDifficulty]} level
            </button>
            <button type="button" className="button button-quiet" onClick={() => { setResult(null); setSelectedQuiz(null); setError('') }}>
              Choose another quiz
            </button>
          </div>
        </article>
      </section>
    )
  }

  if (attemptQuestions.length > 0) {
    return (
      <section className="practice-page">
        <div className="practice-heading">
          <div>
            <p className="eyebrow">{difficultyLabels[selectedQuiz.currentDifficulty].toUpperCase()} LEVEL</p>
            <h1>{selectedQuiz.title}</h1>
            <p className="practice-muted">Answer all 10 questions. Choose “Skip” if you are unsure; skipped questions count as incorrect.</p>
          </div>
          <button type="button" className="button button-quiet" onClick={() => setAttemptQuestions([])}>Exit quiz</button>
        </div>
        {error && <div className="alert alert-error" role="alert">{error}</div>}
        <form className="practice-questions" onSubmit={submitAttempt}>
          {attemptQuestions.map((question, index) => (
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
    const pool = selectedQuiz.questionPools?.[selectedQuiz.currentDifficulty] ?? []
    return (
      <section className="practice-page">
        <p className="eyebrow">MATH PRACTICE</p>
        <h1>{selectedQuiz.title}</h1>
        <article className="practice-start-card">
          <span className={`difficulty-badge difficulty-${selectedQuiz.currentDifficulty.toLowerCase()}`}>
            {difficultyLabels[selectedQuiz.currentDifficulty]}
          </span>
          <p>Your current level for this topic. Each attempt draws 10 questions from a pool of {pool.length}.</p>
          <div className="practice-actions">
            <button type="button" className="button button-primary" onClick={startAttempt}>Start 10-question quiz</button>
            <button type="button" className="button button-quiet" onClick={() => setSelectedQuiz(null)}>Back to topics</button>
          </div>
        </article>
      </section>
    )
  }

  return (
    <section className="practice-page">
      <p className="eyebrow">MATH PRACTICE</p>
      <h1>Practice at your pace</h1>
      <p className="practice-intro">Choose a topic. Your difficulty adjusts independently for each one based on your quiz score.</p>
      {error && <div className="alert alert-error" role="alert">{error}</div>}
      {quizzes.length === 0 ? (
        <p className="practice-muted">No premade quizzes are available right now.</p>
      ) : (
        <div className="practice-topic-grid">
          {quizzes.map((quiz) => (
            <article className="practice-topic-card" key={quiz.id}>
              <span className={`difficulty-badge difficulty-${quiz.currentDifficulty.toLowerCase()}`}>
                {difficultyLabels[quiz.currentDifficulty]} level
              </span>
              <h2>{quiz.title}</h2>
              <p>12 questions in each level; each attempt uses 10.</p>
              <button type="button" className="button button-secondary" onClick={() => { setSelectedQuiz(quiz); setError('') }}>
                Open topic
              </button>
            </article>
          ))}
        </div>
      )}
      <p className="practice-disclaimer">Starter practice bank with representative skills across school grade bands; it is not a comprehensive curriculum.</p>
    </section>
  )
}

export default PracticePanel
