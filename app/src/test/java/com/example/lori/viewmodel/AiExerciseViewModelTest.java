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
    public void answerText_filled_isGradedOnce() {
        assertTrue(viewModel.answerText("Goes"));
        assertNotNull(viewModel.getAnswer().getValue());
        assertTrue(viewModel.getAnswer().getValue().correct);

        //Câu đã chấm: lần gửi thứ hai bị bỏ qua, điểm không đổi
        assertTrue(viewModel.answerText("went"));
        assertEquals(Integer.valueOf(1), viewModel.getCorrectCount().getValue());
    }
}
