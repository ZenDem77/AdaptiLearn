package com.csit321g4.zenzone.adaptilearn.config;

import com.csit321g4.zenzone.adaptilearn.entity.Difficulty;
import com.csit321g4.zenzone.adaptilearn.entity.Question;
import com.csit321g4.zenzone.adaptilearn.entity.Quiz;
import com.csit321g4.zenzone.adaptilearn.repository.QuestionRepository;
import com.csit321g4.zenzone.adaptilearn.repository.QuizRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
@Order(1)
public class MathQuizSeeder implements CommandLineRunner {

    private final QuizRepository quizRepository;
    private final QuestionRepository questionRepository;

    public MathQuizSeeder(QuizRepository quizRepository, QuestionRepository questionRepository) {
        this.quizRepository = quizRepository;
        this.questionRepository = questionRepository;
    }

    @Override
    public void run(String... args) {
        seedQuiz("number-operations", "Number & Operations", numberQuestions());
        seedQuiz("algebra-patterns", "Algebra & Patterns", algebraQuestions());
        seedQuiz("geometry-data", "Geometry & Data", geometryQuestions());
    }

    private void seedQuiz(String topicKey, String title, List<SeedQuestion> questions) {
        Quiz quiz = quizRepository.findByTopicKey(topicKey).orElseGet(() -> {
            Quiz created = new Quiz();
            created.setTopicKey(topicKey);
            created.setTitle(title);
            return quizRepository.save(created);
        });

        for (Difficulty difficulty : Difficulty.values()) {
            List<SeedQuestion> tierQuestions = questions.stream()
                    .filter(question -> question.difficulty() == difficulty)
                    .toList();
            List<String> existingQuestionTexts = questionRepository
                    .findByQuizIdAndDifficulty(quiz.getId(), difficulty)
                    .stream()
                    .map(Question::getText)
                    .toList();
            tierQuestions.stream()
                    .filter(question -> !existingQuestionTexts.contains(question.text()))
                    .map(question -> toQuestion(quiz, question))
                    .forEach(questionRepository::save);
        }
    }

    private Question toQuestion(Quiz quiz, SeedQuestion seed) {
        Question question = new Question();
        question.setQuiz(quiz);
        question.setDifficulty(seed.difficulty());
        question.setText(seed.text());
        question.setCorrectAnswer(seed.answer());
        question.setOptions(List.of(seed.answer(), seed.wrongOne(), seed.wrongTwo(), seed.wrongThree()));
        question.setSkillTag(seed.skill());
        question.setGradeBand(seed.gradeBand());
        return question;
    }

    private List<SeedQuestion> numberQuestions() {
        return new ArrayList<>(List.of(
                q(Difficulty.EASY, "Place value", "Grades 3-5", "In 4,582, what is the value of the digit 5?", "500", "50", "5,000", "5"),
                q(Difficulty.EASY, "Multiplication", "Grades 3-5", "What is 7 × 8?", "56", "54", "48", "64"),
                q(Difficulty.EASY, "Division", "Grades 3-5", "What is 63 ÷ 9?", "7", "6", "8", "9"),
                q(Difficulty.EASY, "Fractions", "Grades 3-5", "Which fraction is equivalent to 1/2?", "3/6", "2/5", "3/4", "1/3"),
                q(Difficulty.EASY, "Fractions", "Grades 3-5", "What is 1/4 + 2/4?", "3/4", "3/8", "2/4", "1/2"),
                q(Difficulty.EASY, "Decimals", "Grades 3-5", "What is 3.6 + 1.2?", "4.8", "4.2", "3.8", "5.2"),
                q(Difficulty.EASY, "Rounding", "Grades 3-5", "Round 347 to the nearest ten.", "350", "340", "300", "400"),
                q(Difficulty.EASY, "Factors", "Grades 3-5", "Which number is a factor of 24?", "6", "5", "7", "9"),
                q(Difficulty.EASY, "Comparing numbers", "Grades 3-5", "Which is greatest?", "0.8", "0.75", "0.7", "0.08"),
                q(Difficulty.EASY, "Fractions", "Grades 3-5", "What is 3/5 of 20?", "12", "8", "10", "15"),
                q(Difficulty.EASY, "Place value", "Grades 3-5", "What is 2,000 + 300 + 40 + 6?", "2,346", "2,436", "2,304", "2,640"),
                q(Difficulty.EASY, "Operations", "Grades 3-5", "What is 45 - 18?", "27", "23", "33", "37"),

                q(Difficulty.MEDIUM, "Ratios", "Grades 6-8", "A recipe uses 2 cups of flour for 3 cups of oats. How much flour is needed for 9 cups of oats?", "6 cups", "3 cups", "9 cups", "12 cups"),
                q(Difficulty.MEDIUM, "Integers", "Grades 6-8", "What is -7 + 12?", "5", "-5", "19", "-19"),
                q(Difficulty.MEDIUM, "Percent", "Grades 6-8", "What is 25% of 80?", "20", "15", "25", "40"),
                q(Difficulty.MEDIUM, "Fractions", "Grades 6-8", "What is 3/4 ÷ 1/2?", "3/2", "3/8", "2/3", "1/4"),
                q(Difficulty.MEDIUM, "Decimals", "Grades 6-8", "What is 2.4 × 0.5?", "1.2", "12", "0.12", "2.9"),
                q(Difficulty.MEDIUM, "Rates", "Grades 6-8", "A car travels 150 km in 3 hours. What is its average speed?", "50 km/h", "45 km/h", "75 km/h", "450 km/h"),
                q(Difficulty.MEDIUM, "Integers", "Grades 6-8", "What is (-4) × 6?", "-24", "24", "-10", "10"),
                q(Difficulty.MEDIUM, "Fractions", "Grades 6-8", "What is 5/6 - 1/3?", "1/2", "4/3", "2/3", "1/3"),
                q(Difficulty.MEDIUM, "Percent", "Grades 6-8", "A $60 jacket is discounted by 10%. What is the sale price?", "$54", "$50", "$56", "$66"),
                q(Difficulty.MEDIUM, "Order of operations", "Grades 6-8", "What is 18 - 2 × 5?", "8", "80", "40", "10"),
                q(Difficulty.MEDIUM, "Proportions", "Grades 6-8", "If 4 notebooks cost $10, how much do 10 notebooks cost at the same rate?", "$25", "$20", "$14", "$40"),
                q(Difficulty.MEDIUM, "Exponents", "Grades 6-8", "What is 2³ × 2²?", "32", "64", "16", "10"),

                q(Difficulty.HARD, "Exponents", "Grades 9-12", "Simplify (x³)(x⁴).", "x⁷", "x¹²", "2x⁷", "x"),
                q(Difficulty.HARD, "Rational numbers", "Grades 9-12", "What is 1/3 + 1/4?", "7/12", "2/7", "1/7", "5/12"),
                q(Difficulty.HARD, "Percent change", "Grades 9-12", "A value increases from 80 to 100. What is the percent increase?", "25%", "20%", "-25%", "125%"),
                q(Difficulty.HARD, "Scientific notation", "Grades 9-12", "Write 0.00052 in scientific notation.", "5.2 × 10⁻⁴", "52 × 10⁻⁴", "5.2 × 10⁴", "0.52 × 10⁻³"),
                q(Difficulty.HARD, "Radicals", "Grades 9-12", "What is √196?", "14", "13", "16", "98"),
                q(Difficulty.HARD, "Quadratics", "Grades 9-12", "Factor x² - 9.", "(x - 3)(x + 3)", "(x - 9)(x + 1)", "(x - 3)²", "x(x - 9)"),
                q(Difficulty.HARD, "Linear equations", "Grades 9-12", "Solve 3(2x - 1) = 15.", "x = 3", "x = 2", "x = 4", "x = 6"),
                q(Difficulty.HARD, "Functions", "Grades 9-12", "If f(x) = 2x² - 1, what is f(3)?", "17", "15", "11", "35"),
                q(Difficulty.HARD, "Systems of equations", "Grades 9-12", "If x + y = 10 and x - y = 2, what is x?", "6", "4", "8", "12"),
                q(Difficulty.HARD, "Sequences", "Grades 9-12", "What is the 10th term of the arithmetic sequence 4, 7, 10, ...?", "31", "30", "34", "28"),
                q(Difficulty.HARD, "Probability", "Grades 9-12", "A fair die is rolled. What is the probability of rolling an even number?", "1/2", "1/3", "2/3", "1/6"),
                q(Difficulty.HARD, "Logarithms", "Grades 9-12", "What is log₁₀(1,000)?", "3", "2", "10", "1")
        ));
    }

    private List<SeedQuestion> algebraQuestions() {
        return new ArrayList<>(List.of(
                q(Difficulty.EASY, "Number patterns", "Grades 3-5", "What number comes next: 5, 10, 15, 20, ...?", "25", "22", "30", "24"),
                q(Difficulty.EASY, "Variables", "Grades 3-5", "If n + 4 = 11, what is n?", "7", "15", "6", "8"),
                q(Difficulty.EASY, "Expressions", "Grades 3-5", "Which expression means 3 more than a number x?", "x + 3", "3x", "x - 3", "3 - x"),
                q(Difficulty.EASY, "Number patterns", "Grades 3-5", "What number comes next: 2, 4, 8, 16, ...?", "32", "24", "18", "20"),
                q(Difficulty.EASY, "Variables", "Grades 3-5", "If 5 × a = 35, what is a?", "7", "6", "30", "40"),
                q(Difficulty.EASY, "Expressions", "Grades 3-5", "Evaluate 2b + 1 when b = 4.", "9", "10", "7", "12"),
                q(Difficulty.EASY, "Number patterns", "Grades 3-5", "What is the rule for 3, 6, 9, 12, ...?", "Add 3", "Add 2", "Multiply by 3", "Add 6"),
                q(Difficulty.EASY, "Variables", "Grades 3-5", "If p - 6 = 8, what is p?", "14", "2", "48", "12"),
                q(Difficulty.EASY, "Expressions", "Grades 3-5", "Which expression means twice a number y?", "2y", "y + 2", "y²", "2 + y"),
                q(Difficulty.EASY, "Number patterns", "Grades 3-5", "What number comes next: 30, 25, 20, 15, ...?", "10", "5", "12", "0"),
                q(Difficulty.EASY, "Variables", "Grades 3-5", "If m ÷ 3 = 6, what is m?", "18", "9", "2", "3"),
                q(Difficulty.EASY, "Expressions", "Grades 3-5", "Evaluate c + 7 when c = 5.", "12", "35", "2", "11"),

                q(Difficulty.MEDIUM, "Linear equations", "Grades 6-8", "Solve 3x + 5 = 20.", "x = 5", "x = 15", "x = 25/3", "x = 3"),
                q(Difficulty.MEDIUM, "Expressions", "Grades 6-8", "Simplify 4a + 3a - 2.", "7a - 2", "7a + 2", "12a - 2", "5a"),
                q(Difficulty.MEDIUM, "Inequalities", "Grades 6-8", "Solve x - 4 > 3.", "x > 7", "x < 7", "x > -1", "x < -1"),
                q(Difficulty.MEDIUM, "Proportional relationships", "Grades 6-8", "If y = 4x, what is y when x = 6?", "24", "10", "20", "2"),
                q(Difficulty.MEDIUM, "Linear equations", "Grades 6-8", "Solve 2(x + 3) = 16.", "x = 5", "x = 8", "x = 10", "x = 13"),
                q(Difficulty.MEDIUM, "Sequences", "Grades 6-8", "What is the 8th term of 2, 5, 8, 11, ...?", "23", "24", "20", "26"),
                q(Difficulty.MEDIUM, "Expressions", "Grades 6-8", "Simplify 5(2x - 3).", "10x - 15", "10x - 3", "7x - 15", "10x + 15"),
                q(Difficulty.MEDIUM, "Coordinate plane", "Grades 6-8", "What is the slope between (1, 2) and (3, 8)?", "3", "2", "6", "1/3"),
                q(Difficulty.MEDIUM, "Linear equations", "Grades 6-8", "Solve 7 - 2x = 1.", "x = 3", "x = -3", "x = 4", "x = 6"),
                q(Difficulty.MEDIUM, "Inequalities", "Grades 6-8", "Solve 4x ≤ 20.", "x ≤ 5", "x ≥ 5", "x ≤ 80", "x ≥ 80"),
                q(Difficulty.MEDIUM, "Functions", "Grades 6-8", "If y = x + 7, what is x when y = 12?", "5", "19", "7", "84"),
                q(Difficulty.MEDIUM, "Systems of equations", "Grades 6-8", "If x + y = 9 and y = 4, what is x?", "5", "13", "36", "4"),

                q(Difficulty.HARD, "Quadratics", "Grades 9-12", "Solve x² = 49.", "x = -7 or x = 7", "x = 7 only", "x = -49 or x = 49", "x = 24.5"),
                q(Difficulty.HARD, "Functions", "Grades 9-12", "What is the slope of y = -2x + 5?", "-2", "5", "2", "-5"),
                q(Difficulty.HARD, "Linear equations", "Grades 9-12", "Solve 5x - 7 = 3x + 9.", "x = 8", "x = 1", "x = 16", "x = -8"),
                q(Difficulty.HARD, "Quadratics", "Grades 9-12", "What are the roots of x² - 5x + 6 = 0?", "2 and 3", "-2 and -3", "1 and 6", "-1 and -6"),
                q(Difficulty.HARD, "Functions", "Grades 9-12", "If f(x) = 3x - 4, what is f(5)?", "11", "15", "19", "7"),
                q(Difficulty.HARD, "Systems of equations", "Grades 9-12", "Solve: x + y = 7 and 2x + y = 11.", "x = 4, y = 3", "x = 3, y = 4", "x = 5, y = 2", "x = 2, y = 5"),
                q(Difficulty.HARD, "Exponent rules", "Grades 9-12", "Simplify (2x²)(3x³).", "6x⁵", "5x⁵", "6x⁶", "5x⁶"),
                q(Difficulty.HARD, "Quadratics", "Grades 9-12", "What is the vertex x-coordinate of y = x² - 6x + 5?", "3", "-3", "6", "5"),
                q(Difficulty.HARD, "Sequences", "Grades 9-12", "An arithmetic sequence has first term 7 and common difference 4. What is its 12th term?", "51", "48", "55", "47"),
                q(Difficulty.HARD, "Functions", "Grades 9-12", "If f(x) = x² + 2, what is f(-3)?", "11", "7", "-7", "5"),
                q(Difficulty.HARD, "Exponential functions", "Grades 9-12", "A population doubles from 200 to 400. What is the growth factor?", "2", "200", "0.5", "400"),
                q(Difficulty.HARD, "Linear equations", "Grades 9-12", "Solve 2(3x + 1) = 4x + 10.", "x = 4", "x = 6", "x = 3", "x = 8")
        ));
    }

    private List<SeedQuestion> geometryQuestions() {
        return new ArrayList<>(List.of(
                q(Difficulty.EASY, "Perimeter", "Grades 3-5", "A square has side length 6 cm. What is its perimeter?", "24 cm", "12 cm", "36 cm", "18 cm"),
                q(Difficulty.EASY, "Area", "Grades 3-5", "What is the area of a rectangle 5 cm long and 3 cm wide?", "15 cm²", "16 cm²", "8 cm²", "30 cm²"),
                q(Difficulty.EASY, "Shapes", "Grades 3-5", "How many sides does a hexagon have?", "6", "5", "7", "8"),
                q(Difficulty.EASY, "Angles", "Grades 3-5", "What type of angle measures 90 degrees?", "Right angle", "Acute angle", "Obtuse angle", "Straight angle"),
                q(Difficulty.EASY, "Fractions and data", "Grades 3-5", "A chart has 4 red and 6 blue counters. What fraction are red?", "2/5", "4/6", "1/2", "3/5"),
                q(Difficulty.EASY, "Time and measurement", "Grades 3-5", "How many centimeters are in 2 meters?", "200", "20", "2,000", "100"),
                q(Difficulty.EASY, "Area", "Grades 3-5", "A rectangle is 8 m long and 2 m wide. What is its area?", "16 m²", "20 m²", "10 m²", "32 m²"),
                q(Difficulty.EASY, "Shapes", "Grades 3-5", "How many vertices does a triangle have?", "3", "2", "4", "6"),
                q(Difficulty.EASY, "Angles", "Grades 3-5", "An angle smaller than 90 degrees is called what?", "Acute", "Obtuse", "Right", "Straight"),
                q(Difficulty.EASY, "Perimeter", "Grades 3-5", "A rectangle has sides 4 cm and 9 cm. What is its perimeter?", "26 cm", "13 cm", "36 cm", "18 cm"),
                q(Difficulty.EASY, "Data", "Grades 3-5", "What is the mode of 2, 3, 3, 5, 7?", "3", "2", "4", "5"),
                q(Difficulty.EASY, "Data", "Grades 3-5", "What is the range of 4, 9, 6, 2?", "7", "6", "11", "5"),

                q(Difficulty.MEDIUM, "Angles", "Grades 6-8", "Two angles in a triangle are 45° and 65°. What is the third angle?", "70°", "60°", "80°", "90°"),
                q(Difficulty.MEDIUM, "Area", "Grades 6-8", "What is the area of a triangle with base 10 cm and height 6 cm?", "30 cm²", "60 cm²", "16 cm²", "36 cm²"),
                q(Difficulty.MEDIUM, "Volume", "Grades 6-8", "What is the volume of a box 4 cm by 3 cm by 5 cm?", "60 cm³", "12 cm³", "20 cm³", "45 cm³"),
                q(Difficulty.MEDIUM, "Coordinate plane", "Grades 6-8", "What is the distance between (0, 0) and (3, 4)?", "5", "7", "4", "3"),
                q(Difficulty.MEDIUM, "Circles", "Grades 6-8", "What is the circumference of a circle with radius 3? Use π.", "6π", "3π", "9π", "12π"),
                q(Difficulty.MEDIUM, "Data", "Grades 6-8", "What is the median of 3, 5, 8, 10, 14?", "8", "7", "10", "5"),
                q(Difficulty.MEDIUM, "Angles", "Grades 6-8", "One angle on a straight line is 128°. What is the other angle?", "52°", "62°", "128°", "232°"),
                q(Difficulty.MEDIUM, "Scale", "Grades 6-8", "On a map, 1 cm represents 5 km. What distance does 4 cm represent?", "20 km", "9 km", "15 km", "25 km"),
                q(Difficulty.MEDIUM, "Area", "Grades 6-8", "A parallelogram has base 9 cm and height 4 cm. What is its area?", "36 cm²", "26 cm²", "18 cm²", "13 cm²"),
                q(Difficulty.MEDIUM, "Probability", "Grades 6-8", "A bag has 3 green and 5 yellow marbles. What is the chance of picking green?", "3/8", "5/8", "3/5", "1/3"),
                q(Difficulty.MEDIUM, "Transformations", "Grades 6-8", "Reflect the point (2, -3) across the x-axis.", "(2, 3)", "(-2, -3)", "(-2, 3)", "(3, 2)"),
                q(Difficulty.MEDIUM, "Volume", "Grades 6-8", "What is the volume of a cube with side length 4 cm?", "64 cm³", "16 cm³", "48 cm³", "12 cm³"),

                q(Difficulty.HARD, "Pythagorean theorem", "Grades 9-12", "A right triangle has legs 6 and 8. What is the hypotenuse?", "10", "12", "14", "100"),
                q(Difficulty.HARD, "Coordinate geometry", "Grades 9-12", "What is the midpoint of (2, 4) and (8, 10)?", "(5, 7)", "(6, 6)", "(10, 14)", "(3, 5)"),
                q(Difficulty.HARD, "Circles", "Grades 9-12", "What is the area of a circle with radius 5?", "25π", "10π", "5π", "50π"),
                q(Difficulty.HARD, "Similarity", "Grades 9-12", "Similar triangles have side ratio 2:3. A side of the smaller is 8. What is the matching larger side?", "12", "10", "14", "16"),
                q(Difficulty.HARD, "Trigonometry", "Grades 9-12", "In a right triangle, sin θ equals which ratio?", "Opposite / hypotenuse", "Adjacent / hypotenuse", "Opposite / adjacent", "Hypotenuse / opposite"),
                q(Difficulty.HARD, "Statistics", "Grades 9-12", "What is the mean of 4, 7, 9, and 12?", "8", "7", "9", "32"),
                q(Difficulty.HARD, "Pythagorean theorem", "Grades 9-12", "A right triangle has hypotenuse 13 and one leg 5. What is the other leg?", "12", "8", "10", "18"),
                q(Difficulty.HARD, "Coordinate geometry", "Grades 9-12", "What is the slope between (-1, 2) and (3, 10)?", "2", "4", "1/2", "8"),
                q(Difficulty.HARD, "Surface area", "Grades 9-12", "A cube has side length 3 cm. What is its surface area?", "54 cm²", "27 cm²", "36 cm²", "18 cm²"),
                q(Difficulty.HARD, "Probability", "Grades 9-12", "A fair coin is flipped twice. What is the probability of two heads?", "1/4", "1/2", "1/3", "3/4"),
                q(Difficulty.HARD, "Statistics", "Grades 9-12", "What is the range of 11, 4, 15, 8, 6?", "11", "9", "15", "7"),
                q(Difficulty.HARD, "Geometry", "Grades 9-12", "What is the sum of the interior angles of a hexagon?", "720°", "540°", "600°", "900°")
        ));
    }

    private SeedQuestion q(Difficulty difficulty,
                           String skill,
                           String gradeBand,
                           String text,
                           String answer,
                           String wrongOne,
                           String wrongTwo,
                           String wrongThree) {
        return new SeedQuestion(difficulty, skill, gradeBand, text, answer, wrongOne, wrongTwo, wrongThree);
    }

    private record SeedQuestion(
            Difficulty difficulty,
            String skill,
            String gradeBand,
            String text,
            String answer,
            String wrongOne,
            String wrongTwo,
            String wrongThree
    ) {
    }
}
