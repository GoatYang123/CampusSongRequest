package campus.melody.service;

import campus.melody.service.GpaCalculatorService.Assessment;
import campus.melody.service.GpaCalculatorService.Category;
import campus.melody.service.GpaCalculatorService.Result;
import campus.melody.service.GpaCalculatorService.TargetStatus;
import campus.melody.web.BusinessException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GpaCalculatorServiceTest {
    private final GpaCalculatorService calculator = new GpaCalculatorService();

    @Test
    void calculatesEachAssessmentWithItsOwnWeight() {
        Result result = calculator.calculate("ICS3U", number("80"), List.of(
                item("Quiz 1", Category.QUIZ, "10", "80"),
                item("Assignment 1", Category.ASSIGNMENT, "20", "90"),
                item("Project 1", Category.PROJECT, "20", null),
                item("Test 1", Category.TEST, "20", "70"),
                item("Final Exam", Category.FINAL_EXAM, "30", null)));

        assertEquals(number("80.00"), result.currentGrade());
        assertEquals("4", result.level());
        assertEquals(number("50.00"), result.completedWeight());
        assertEquals(number("50.00"), result.remainingWeight());
        assertEquals(number("80.00"), result.requiredRemainingAverage());
        assertEquals(number("90.00"), result.maximumPossible());
        assertEquals(TargetStatus.ON_TRACK, result.targetStatus());
        assertEquals(3, result.completedCount());
    }

    @Test
    void countsARealZeroScoreButTreatsBlankAsUpcoming() {
        Result result = calculator.calculate("Course", number("50"), List.of(
                item("Project", Category.PROJECT, "50", "0"),
                item("Final Exam", Category.FINAL_EXAM, "50", null)));

        assertEquals(number("0.00"), result.currentGrade());
        assertEquals(number("50.00"), result.completedWeight());
        assertEquals(number("100.00"), result.requiredRemainingAverage());
    }

    @Test
    void predictsAnImpossibleTarget() {
        Result result = calculator.calculate("Course", number("95"), List.of(
                item("Quiz", Category.QUIZ, "60", "50"),
                item("Final Exam", Category.FINAL_EXAM, "40", null)));

        assertEquals(number("162.50"), result.requiredRemainingAverage());
        assertEquals(number("70.00"), result.maximumPossible());
        assertEquals(TargetStatus.NOT_POSSIBLE, result.targetStatus());
    }

    @Test
    void handlesCompletedCourseWithoutDividingByZero() {
        Result result = calculator.calculate("Course", number("85"), List.of(
                item("Project", Category.PROJECT, "100", "90")));

        assertEquals(number("100.00"), result.completedWeight());
        assertEquals(number("0.00"), result.remainingWeight());
        assertNull(result.requiredRemainingAverage());
        assertEquals(TargetStatus.ALREADY_REACHED, result.targetStatus());
    }

    @Test
    void calculatesAndGuidesBeforeWholeCourseIsPlanned() {
        Result result = calculator.calculate("ICS3U", number("80"), List.of(
                item("Quiz", Category.QUIZ, "20", "80"),
                item("Project", Category.PROJECT, "30", null)));

        assertEquals(number("80.00"), result.currentGrade());
        assertEquals(number("20.00"), result.completedWeight());
        assertEquals(number("50.00"), result.plannedWeight());
        assertEquals(number("50.00"), result.unassignedWeight());
        assertEquals(number("80.00"), result.remainingWeight());
        assertEquals(number("80.00"), result.requiredRemainingAverage());
        assertEquals(number("96.00"), result.maximumPossible());
        assertEquals(TargetStatus.ON_TRACK, result.targetStatus());
    }

    @Test
    void rejectsWeightTotalAboveOneHundred() {
        BusinessException error = assertThrows(BusinessException.class, () -> calculator.calculate(
                "Course", number("80"), List.of(
                        item("Quiz", Category.QUIZ, "60", "80"),
                        item("Project", Category.PROJECT, "50", null))));
        assertEquals(400, error.status().value());
    }

    @Test
    void rejectsInvalidScoresWeightsAndEmptyCompletedSet() {
        assertThrows(BusinessException.class, () -> calculator.calculate("Course", number("80"),
                List.of(item("Quiz", Category.QUIZ, "100", "100.01"))));
        assertThrows(BusinessException.class, () -> calculator.calculate("Course", number("80"),
                List.of(item("Quiz", Category.QUIZ, "0", "80"))));
        assertThrows(BusinessException.class, () -> calculator.calculate("Course", number("80"),
                List.of(item("Quiz", Category.QUIZ, "100", null))));
    }

    @Test
    void rejectsDuplicateNamesAndMultipleFinalExams() {
        assertThrows(BusinessException.class, () -> calculator.calculate("Course", number("80"), List.of(
                item("Task", Category.QUIZ, "50", "80"),
                item("task", Category.TEST, "50", "90"))));
        assertThrows(BusinessException.class, () -> calculator.calculate("Course", number("80"), List.of(
                item("Final A", Category.FINAL_EXAM, "50", "80"),
                item("Final B", Category.FINAL_EXAM, "50", "90"))));
    }

    private static Assessment item(String name, Category category, String weight, String score) {
        return new Assessment(name, category, number(weight), score == null ? null : number(score));
    }

    private static BigDecimal number(String value) {
        return new BigDecimal(value);
    }
}
