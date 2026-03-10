package com.ai.engineered.totalfaq.service;

import com.ai.engineered.totalfaq.dtos.TotalFaqRequest;
import com.ai.engineered.totalfaq.dtos.TotalFaqResponse;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class TotalFaqService {

    private static final Logger log = LoggerFactory.getLogger(TotalFaqService.class);

    private final ChatClient chatClient;

    private final VectorStore vectorStore;

    @Value("classpath:/prompt-templates/RAG-QA-Prompt.st")
    private Resource ragQAPrompt;

    public TotalFaqService(ChatClient.Builder chatClientBuilder, @Qualifier("qaVectorStore") VectorStore vectorStore) {
        this.chatClient = chatClientBuilder.build();
        this.vectorStore = vectorStore;
    }

    public TotalFaqResponse retrieveAnswer(TotalFaqRequest totalFaqRequest) {
        var results = vectorStore.similaritySearch(SearchRequest.builder()
                .query(totalFaqRequest.prompt())
                .build());

        log.info("results: {} \n size: {}", results, results.size());

        var context = results
                .stream()
                .filter(Objects::nonNull)
                .filter(result -> result.getScore()>0.8) // you can adjust the threshold based on your needs
                .limit(2) // limit to top 2 results for context
                .map(result -> result.getText())
                .collect(Collectors.joining("\n"));

        if(StringUtils.isNotBlank(context)) {
            log.info("Matched context: {}", context);
            PromptTemplate promptTemplate = new PromptTemplate(ragQAPrompt);
            var promptMessage = promptTemplate.createMessage(Map.of(
                    "input", totalFaqRequest.prompt(),
                    "context", context
            ));
            var prompt = new Prompt(promptMessage);
            var response = chatClient.prompt(prompt)
                    .call()
                    .content();
            return new TotalFaqResponse(response);
        } else{
            log.info("No relevant context found for the query: {}", totalFaqRequest.prompt());
             return new TotalFaqResponse("Sorry, I couldn't find relevant information to answer your question.");
        }
    }

}
