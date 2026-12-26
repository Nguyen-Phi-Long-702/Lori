package com.example.lori.viewmodel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import android.app.Application;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.MutableLiveData;

import com.example.lori.data.remote.dto.AiExerciseResponse;
import com.example.lori.repository.AiRepository;
import com.example.lori.repository.ApiResult;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.mockito.MockedConstruction;
import org.mockito.Mockito;

import java.util.Arrays;
import java.util.Collections;

public class AiExerciseViewModelTest {

    //Cho LiveData chạy đồng bộ trên luồng test, không cần Looper của Android
    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private MockedConstruction<AiRepository> aiRepositoryConstruction;
    private AiExerciseViewModel viewModel;

    @Before
    public void setUp() {
        aiRepositoryConstruction = Mockito.mockConstruction(AiRepository.class);
        viewModel = new AiExerciseViewModel(mock(Application.class));
        AiRepository aiRepository = aiRepositoryConstruction.constructed().get(0);

        AiExerciseResponse.Exercise fill = new AiExerciseResponse.Exercise();
        fill.type = "fill_blank";
        fill.question = "She ___ to school.";
        fill.answers = Collections.singletonList("goes");
        fill.explanation = "Chủ ngữ ngôi thứ ba số ít";
        AiExerciseResponse body = new AiExerciseResponse();
        body.exercises = Collections.singletonList(fill);
        when(aiRepository.generateExercise("grammar", 3))
                .thenReturn(new MutableLiveData<>(ApiResult.success(body, 200)));

        viewModel.start("grammar", 3);
    }

    @Test
    public void practiceMore_filtersMalformedExercisesAndRejectsInvalidChoice() {
        AiExerciseResponse.Exercise valid = viewModel.getCurrentExercise();
        AiExerciseResponse.Exercise choice = new AiExerciseResponse.Exercise();
        choice.type = "multiple_choice";
        choice.question = valid.question;
        choice.explanation = valid.explanation;
        choice.options = Arrays.asList("a", "b");
        choice.answerIndex = 0;
        AiExerciseResponse.Exercise empty = new AiExerciseResponse.Exercise();
        empty.type = "fill_blank";
        empty.question = valid.question;
        empty.explanation = valid.explanation;
        empty.answers = Collections.emptyList();
        AiExerciseResponse body = new AiExerciseResponse();
        body.exercises = Arrays.asList(null, empty, choice, valid);
        when(aiRepositoryConstruction.constructed().get(0).generateExercise("grammar", 3))
                .thenReturn(new MutableLiveData<>(ApiResult.success(body, 200)));
        viewModel.practiceMore();
        assertEquals(Collections.singletonList(valid), viewModel.getExercises().getValue());

        choice.options = Arrays.asList("a", "b", "c", "d");
        choice.answerIndex = 4;
        body.exercises = Collections.singletonList(choice);
        viewModel.practiceMore();
        assertNull(viewModel.getExercises().getValue());
        assertNotNull(viewModel.getErrorMessage().getValue());

        choice.answerIndex = 3;
        viewModel.practiceMore();
        viewModel.answerChoice(-1);
        viewModel.answerChoice(4);
        assertNull(viewModel.getAnswer().getValue());
        viewModel.answerChoice(3);
        assertTrue(viewModel.getAnswer().getValue().correct);
        assertTrue(viewModel.answerAt(0).correct);
        assertEquals("d", viewModel.answerAt(0).text);
    }

    @After
    public void tearDown() {
        aiRepositoryConstruction.close();
    }

    @Test
    public void answerText_blank_returnsFalseAndLeavesTheQuestionUnanswered() {
        assertFalse(viewModel.answerText(""));
        assertFalse(viewModel.answerText("   "));
        assertFalse(viewModel.answerText(null));

        assertNull(viewModel.getAnswer().getValue());
    }

    @Test
    public void exitConfirmationOnlyAppliesBeforeShowingResults() {
        assertTrue(viewModel.isInProgress());
        assertFalse(viewModel.hasAnswers());
        viewModel.answerText("Goes");
        assertTrue(viewModel.hasAnswers());
        assertEquals("Goes", viewModel.answerAt(0).text);
        assertTrue(viewModel.isInProgress());
        viewModel.next();
        assertFalse(viewModel.isInProgress());
    }

    @Test
    public void answerText_filled_isGradedOnce() {
        assertTrue(viewModel.answerText("Goes"));
        assertNotNull(viewModel.getAnswer().getValue());
        assertTrue(viewModel.getAnswer().getValue().correct);
        assertTrue(viewModel.answerAt(0).correct);
        assertEquals("Goes", viewModel.answerAt(0).text);

        //Câu đã chấm: lần gửi thứ hai bị bỏ qua, điểm không đổi
        assertTrue(viewModel.answerText("went"));
        assertEquals(Integer.valueOf(1), viewModel.getCorrectCount().getValue());
    }
}
