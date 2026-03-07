package com.example.boardgamebuddy;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.evaluation.EvaluationRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.retry.annotation.Recover;
import org.springframework.stereotype.Service;


@Service
public class SpringAiBoardGameService implements BoardGameService {

    private final ChatClient chatClient;
    private final CustomRelevancyEvaluator evaluator;
    private final GameRulesService gameRulesService;

    @Value("classpath:/promptTemplates/questionPromptTemplate.st")
    Resource questionPromptTemplate;

    @Value("classpath:/promptTemplates/systemPromptTemplate.st")
    Resource promptTemplate;


    public SpringAiBoardGameService(ChatClient.Builder chatClientBuilder, GameRulesService gameRulesService) {
        var chatOptions = ChatOptions.builder()
//                .model("gpt-4o-mini")
                .build();

        this.chatClient = chatClientBuilder
                .defaultOptions(chatOptions)
                .build();

        this.evaluator = new CustomRelevancyEvaluator(chatClientBuilder);
        this.gameRulesService = gameRulesService;
    }

    @Override
    public Answer askQuestion(Question question) {
        var gameRules = gameRulesService.getRulesFor(question.gameTitle());

        var answerText = chatClient.prompt()
                .system(systemSpec -> systemSpec
                        .text(promptTemplate)
                        .param("gameTitle", question.gameTitle())
                        .param("rules", gameRules))
                .user(question.question())
                .call()
                .content();

        return new Answer(question.gameTitle(), answerText);
    }

//    @Override
//    @Retryable(retryFor = AnswerNotRelevantException.class)
//    public Answer askQuestion(@Valid Question question) {
//        var answerText = chatClient.prompt()
//                .user(question.question())
//                .call()
//                .content();
//
//        evaluateRelevancy(question, answerText);
//
//        return new Answer(answerText);
//    }

    @Recover
    public Answer recover(AnswerNotRelevantException e) {
        return new Answer(null, "I'm sorry, I wasn't able to answer the question.");
    }

    private void evaluateRelevancy(Question question, String answerText) {
        var evaluationRequest = new EvaluationRequest(question.question(), answerText);
        var evaluationResponse = evaluator.evaluate(evaluationRequest);
        if (!evaluationResponse.isPass()) {
            throw new AnswerNotRelevantException(question.question(), answerText);
        }
    }

}
