import { useEffect, useState } from 'react'
import { request } from './api'

const difficultyLabels = {
  EASY: 'Foundation',
  MEDIUM: 'Growing',
  HARD: 'Challenge',
}

function lessonKey(quiz) {
  return String(quiz.lessonId ?? quiz.lessonTitle)
}

function shuffled(items) {
  const result = [...items]
  for (let index = result.length - 1; index > 0; index -= 1) {
    const swapIndex = Math.floor(Math.random() * (index + 1))
    ;[result[index], result[swapIndex]] = [result[swapIndex], result[index]]
  }
  return result
}

function LessonQuizPanel({ onProgressUpdated }) {
  const [quizzes, setQuizzes] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [selectedLessonFilter, setSelectedLessonFilter] = useState('ALL')
  const [selectedLesson, setSelectedLesson] = useState(null)
  const [lessonLoading, setLessonLoading] = useState(false)
  const [lessonDocumentUrl, setLessonDocumentUrl] = useState('')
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

  useEffect(() => {
    if (!lessonDocumentUrl) return undefined
    return () => URL.revokeObjectURL(lessonDocumentUrl)
  }, [lessonDocumentUrl])

  const openLesson = async (lessonId) => {
    setLessonLoading(true)
    setSelectedLesson(null)
    setLessonDocumentUrl('')
    setSelectedQuiz(null)
    setQuestions([])
    setResult(null)
    setError('')
    try {
      const lesson = await request(`/lessons/${lessonId}`)
      setSelectedLesson(lesson)
      if (lesson.documentFileName) {
        const documentBlob = await request(`/lessons/${lessonId}/document`, { responseType: 'blob' })
        setLessonDocumentUrl(URL.createObjectURL(documentBlob))
      }
    } catch (loadError) {
      setError(loadError.message)
    } finally {
      setLessonLoading(false)
    }
  }

  const closeLesson = () => {
    setSelectedLesson(null)
    setLessonDocumentUrl('')
    setError('')
  }

  const openQuiz = (quiz) => {
    setSelectedLesson(null)
    setLessonDocumentUrl('')
    setSelectedQuiz(quiz)
    setDifficulty(quiz.currentDifficulty ?? 'MEDIUM')
    setResult(null)
    setQuestions([])
    setError('')
  }

  const startAttempt = (level = difficulty) => {
    const pool = selectedQuiz?.questionPools?.[level] ?? []
    if (pool.length === 0) {
      setError('This lesson quiz has no questions at the recommended level yet.')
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
      onProgressUpdated()
    } catch (submitError) {
      setError(submitError.message)
    } finally {
      setSubmitting(false)
    }
  }

  const lessonOptions = Array.from(new Map(quizzes.map((quiz) => [
    lessonKey(quiz),
    { key: lessonKey(quiz), title: quiz.lessonTitle },
  ])).values()).sort((first, second) => first.title.localeCompare(second.title))
  const visibleQuizzes = selectedLessonFilter === 'ALL'
    ? quizzes
    : quizzes.filter((quiz) => lessonKey(quiz) === selectedLessonFilter)
  const groupedQuizzes = visibleQuizzes.reduce((groups, quiz) => {
    const key = lessonKey(quiz)
    let group = groups.find((item) => item.key === key)
    if (!group) {
      group = { key, title: quiz.lessonTitle, quizzes: [] }
      groups.push(group)
    }
    group.quizzes.push(quiz)
    return groups
  }, [])

  if (loading) {
    return <p className="practice-status" role="status">Loading lesson quizzes...</p>
  }

  if (lessonLoading) {
    return <p className="practice-status" role="status">Loading lesson materials...</p>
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

  if (selectedLesson) {
    const hasLessonMaterials = Boolean(selectedLesson.content || selectedLesson.documentFileName)
    return (
      <section className="practice-page lesson-reader">
        <div className="practice-heading">
          <div>
            <p className="eyebrow">LESSON MATERIAL</p>
            <h1>{selectedLesson.title}</h1>
            {selectedLesson.description && <p className="practice-muted">{selectedLesson.description}</p>}
          </div>
          <button type="button" className="button button-quiet" onClick={closeLesson}>Back to lessons</button>
        </div>
        {error && <div className="alert alert-error" role="alert">{error}</div>}
        {!hasLessonMaterials ? (
          <p className="practice-muted">No written content or PDF has been added to this lesson yet.</p>
        ) : (
          <>
            {selectedLesson.content && (
              <article className="lesson-reader-content">
                <h2>Lesson notes</h2>
                <p>{selectedLesson.content}</p>
              </article>
            )}
            {selectedLesson.documentFileName && (
              <section className="lesson-reader-document" aria-labelledby="lesson-document-title">
                <div className="lesson-reader-document-heading">
                  <h2 id="lesson-document-title">{selectedLesson.documentFileName}</h2>
                  {lessonDocumentUrl && (
                    <a className="button button-secondary" href={lessonDocumentUrl} download={selectedLesson.documentFileName}>
                      Download PDF
                    </a>
                  )}
                </div>
                {lessonDocumentUrl
                  ? <iframe className="lesson-pdf-preview" src={lessonDocumentUrl} title={`PDF preview: ${selectedLesson.documentFileName}`} />
                  : <p className="practice-muted">The PDF preview is unavailable. Go back and reopen this lesson to try again.</p>}
              </section>
            )}
          </>
        )}
      </section>
    )
  }

  if (result) {
    const lowerThreshold = result.lowerScoreThreshold ?? selectedQuiz.lowerScoreThreshold ?? 60
    const upperThreshold = result.upperScoreThreshold ?? selectedQuiz.upperScoreThreshold ?? 80
    const stayedAtBoundary = result.completedDifficulty === result.nextDifficulty &&
      ((result.scorePercent < lowerThreshold && result.completedDifficulty === 'EASY') ||
        (result.scorePercent > upperThreshold && result.completedDifficulty === 'HARD'))
    let feedback = 'Your next attempt stays at the same level.'
    if (result.nextDifficulty !== result.completedDifficulty) {
      feedback = `Your next attempt moves to ${difficultyLabels[result.nextDifficulty]} difficulty.`
    } else if (stayedAtBoundary) {
      feedback = `You are at the ${difficultyLabels[result.nextDifficulty].toLowerCase()} end of this quiz, so your next attempt stays here.`
    }

    return (
      <section className="practice-page">
        <p className="eyebrow">QUIZ COMPLETE</p>
        <h1>{selectedQuiz.lessonTitle}</h1>
        <article className="practice-result">
          <p className="practice-muted">{selectedQuiz.title} · {difficultyLabels[difficulty]}</p>
          <span className="practice-result-score">{result.scorePercent}%</span>
          <p>You got {result.correctCount} of {result.totalQuestions} questions correct.</p>
          <p>Completion time: {result.completionTimeSeconds} seconds.</p>
          <h2>{feedback}</h2>
          <p className="practice-muted">Scores below {lowerThreshold}% move down a level. Scores above {upperThreshold}% move up. Scores from {lowerThreshold}% through {upperThreshold}% stay at the same level.</p>
          <div className="practice-actions">
            <button type="button" className="button button-primary" onClick={() => {
              const nextDifficulty = result.nextDifficulty
              setDifficulty(nextDifficulty)
              setSelectedQuiz((current) => ({ ...current, currentDifficulty: nextDifficulty }))
              startAttempt(nextDifficulty)
            }}>
              {result.nextDifficulty === result.completedDifficulty
                ? 'Try the same level again'
                : `Try ${difficultyLabels[result.nextDifficulty]} level`}
            </button>
            <button type="button" className="button button-quiet" onClick={() => {
              setSelectedQuiz(null)
              setResult(null)
              setQuestions([])
              setAnswers({})
              setStartedAt(0)
              setError('')
            }}>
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
            <p className="practice-muted">Answer as many as you can. Unanswered questions earn 0 points and remain in the total.</p>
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
          <p>Your recommended level is {difficultyLabels[difficulty]}. Your level changes based on your score.</p>
          {error && <div className="alert alert-error" role="alert">{error}</div>}
          <div className="practice-actions">
            <button type="button" className="button button-primary" disabled={!selectedQuiz.questionPools[difficulty]?.length} onClick={() => startAttempt()}>
              Start {selectedQuiz.questionPools[difficulty]?.length ?? 0}-question {difficultyLabels[difficulty]} quiz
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
      <div className="practice-title-row">
        <div>
          <p className="eyebrow">LESSON PRACTICE</p>
          <h1>Practice your lessons</h1>
        </div>
        <label className="practice-filter">
          <span>Filter by lesson</span>
          <select
            aria-label="Filter quizzes by lesson"
            value={selectedLessonFilter}
            onChange={(event) => setSelectedLessonFilter(event.target.value)}
            disabled={lessonOptions.length === 0}
          >
            <option value="ALL">All lessons</option>
            {lessonOptions.map((lesson) => (
              <option key={lesson.key} value={lesson.key}>{lesson.title}</option>
            ))}
          </select>
        </label>
      </div>
      <p className="practice-intro">Take a quiz linked to a lesson. Your score and completion time are saved with each attempt.</p>
      {error && <div className="alert alert-error" role="alert">{error}</div>}
      {quizzes.length === 0 ? (
        <p className="practice-muted">No lesson-linked quizzes are available right now.</p>
      ) : (
        groupedQuizzes.length === 0 ? (
          <p className="practice-muted">No quizzes are available for this lesson.</p>
        ) : groupedQuizzes.map((group) => (
          <section className="practice-lesson-group" key={group.key} aria-labelledby={`lesson-group-${group.key}`}>
            <div className="practice-lesson-heading">
              <h2 id={`lesson-group-${group.key}`}>{group.title}</h2>
              <span>{group.quizzes.length} {group.quizzes.length === 1 ? 'quiz' : 'quizzes'}</span>
            </div>
            <div className="practice-topic-grid">
              {group.quizzes.map((quiz) => (
                <article className="practice-topic-card" key={quiz.id}>
                  <h3>{quiz.title}</h3>
                  <p>{Object.values(quiz.questionPools).reduce((total, pool) => total + pool.length, 0)} questions across all levels.</p>
                  <div className="practice-topic-actions">
                    <button type="button" className="button button-quiet" onClick={() => openLesson(quiz.lessonId)}>
                      View lesson
                    </button>
                    <button type="button" className="button button-secondary" onClick={() => openQuiz(quiz)}>
                      Open lesson quiz
                    </button>
                  </div>
                </article>
              ))}
            </div>
          </section>
        ))
      )}
    </section>
  )
}

export default LessonQuizPanel
