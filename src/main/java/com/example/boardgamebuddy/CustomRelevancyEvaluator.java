package com.example.boardgamebuddy;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.evaluation.EvaluationRequest;
import org.springframework.ai.evaluation.EvaluationResponse;
import org.springframework.ai.evaluation.Evaluator;
import org.springframework.lang.Nullable;

import java.util.Map;

/**
 * Custom Relevancy Evaluator that handles whitespace issues in evaluation responses.
 * This evaluator trims the response before comparing with "YES" to handle cases where
 * weaker models may include line breaks or extra whitespace.
 */
public class CustomRelevancyEvaluator implements Evaluator {

    private static final PromptTemplate DEFAULT_PROMPT_TEMPLATE = new PromptTemplate("""
            Your task is to evaluate if the response for the query
            is in line with the context information provided.

            You have two options to answer. Either YES or NO.

            Answer YES, if the response for the query
            is in line with context information otherwise NO.

            Query:
            {query}

            Response:
            {response}

            Context:
            {context}

            Answer:
        """);

    private final ChatClient.Builder chatClientBuilder;
    private final PromptTemplate promptTemplate;

    public CustomRelevancyEvaluator(ChatClient.Builder chatClientBuilder) {
        this(chatClientBuilder, null);
    }

    private CustomRelevancyEvaluator(ChatClient.Builder chatClientBuilder, @Nullable PromptTemplate promptTemplate) {
        this.chatClientBuilder = chatClientBuilder;
        this.promptTemplate = promptTemplate != null ? promptTemplate : DEFAULT_PROMPT_TEMPLATE;
    }

    @Override
    public EvaluationResponse evaluate(EvaluationRequest evaluationRequest) {
        var prompt = promptTemplate.create(Map.of(
                "query", evaluationRequest.getUserText(),
                "response", evaluationRequest.getResponseContent(),
                "context", evaluationRequest.getDataList()
        ));

        var evaluationResponse = chatClientBuilder.build()
                .prompt(prompt)
                .call()
                .content();

        // Trim whitespace and do case-insensitive comparison
        boolean passing = evaluationResponse != null &&
                          evaluationResponse.trim().equalsIgnoreCase("YES");

        float score = passing ? 1.0f : 0.0f;

        return new EvaluationResponse(passing, score, "", Map.of());
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private ChatClient.Builder chatClientBuilder;
        private PromptTemplate promptTemplate;

        private Builder() {
        }

        public Builder chatClientBuilder(ChatClient.Builder chatClientBuilder) {
            this.chatClientBuilder = chatClientBuilder;
            return this;
        }

        public Builder promptTemplate(PromptTemplate promptTemplate) {
            this.promptTemplate = promptTemplate;
            return this;
        }

        public CustomRelevancyEvaluator build() {
            return new CustomRelevancyEvaluator(chatClientBuilder, promptTemplate);
        }
    }
}
