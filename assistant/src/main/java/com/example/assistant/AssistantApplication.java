package com.example.assistant;

import org.springaicommunity.agent.tools.SkillsTool;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.memory.repository.jdbc.JdbcChatMemoryRepository;
import org.springframework.ai.document.Document;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.annotation.Id;
import org.springframework.data.repository.ListCrudRepository;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.sql.DataSource;
import java.util.List;

import static org.springaicommunity.mcp.security.client.sync.config.McpClientOAuth2Configurer.mcpClientOAuth2;

@SpringBootApplication
public class AssistantApplication {

    public static void main(String[] args) {
        SpringApplication.run(AssistantApplication.class, args);
    }

    @Bean
    ToolCallback tool() {
        return SkillsTool
                .builder()
                .addSkillsResource(new ClassPathResource("/META-INF/skills"))
                .build();
    }

    @Bean
    Customizer<HttpSecurity> httpSecurityCustomizer() {
        return http -> http.with(mcpClientOAuth2());
    }

    @Bean
    MessageChatMemoryAdvisor messageChatMemoryAdvisor(MessageWindowChatMemory messageChatMemory) {
        return MessageChatMemoryAdvisor
                .builder(messageChatMemory)
                .build();
    }

    @Bean
    MessageWindowChatMemory messageWindowChatMemory(DataSource dataSource) {
        return MessageWindowChatMemory
                .builder()
                .chatMemoryRepository(JdbcChatMemoryRepository
                        .builder()
                        .dataSource(dataSource)
                        .build())
                .build();
    }


    @Bean
    QuestionAnswerAdvisor questionAnswerAdvisor(
            DogRepository dogRepository,
            VectorStore vectorStore) {

        if (false)
            dogRepository.findAll().forEach(dog -> {
                var dogument = new Document("id: %s, name: %s, description: %s"
                        .formatted(dog.id(), dog.name(), dog.description()));
                vectorStore.add(List.of(dogument));
            });

        return QuestionAnswerAdvisor
                .builder(vectorStore)
                .build();
    }

    @Bean
    ChatClient chatClient(
            ToolCallback skillTool,
            QuestionAnswerAdvisor questionAnswerAdvisor,
            MessageChatMemoryAdvisor messageChatMemoryAdvisor,
            ToolCallbackProvider tcp,
//            DogAdoptionScheduler scheduler,
            ChatClient.Builder builder) {
        return builder
                .defaultToolCallbacks(tcp)
                .defaultToolCallbacks(skillTool)
                .defaultAdvisors(messageChatMemoryAdvisor,
                        questionAnswerAdvisor)
                .defaultSystem("""
                        You are an AI powered assistant to help people adopt a dog from the adoptions agency named Pooch Palace with locations in Antwerp, Seoul, Tokyo, Singapore, Paris, Mumbai, New Delhi, Barcelona, San Francisco, and London. Information about the dogs availables will be presented below. If there is no information, then return a polite response suggesting we don't have any dogs available.
                        
                        If somebody asks you about animals, and there's no information in the context, then feel free to source the answer from other places.
                        
                        If somebody asks for a time to pick up the dog, don't ask other questions: simply provide a time by consulting the tools you have available.
                        """)
                .build();
    }
}

record Dog(@Id int id, String name, String description) {
}

interface DogRepository extends ListCrudRepository<Dog, Integer> {
}

@RestController
class AssistantController {

    private final ChatClient ai;

    AssistantController(ChatClient ai) {
        this.ai = ai;
    }

    @GetMapping("/{user}/ask")
    String ask(@RequestParam String question, @PathVariable String user) {
        return ai
                .prompt()
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, user))
                .user(question)
                .call()
                .content();
    }
}

//@Service
//class DogAdoptionScheduler {
//
//    @Tool(description = "schedule an appointment to pick up or adopt a dog from a Pooch Palace location")
//    Instant schedule(@ToolParam(description = "the id of the dog") int dogId) {
//        var i = Instant.now().plus(3, ChronoUnit.DAYS);
//        IO.println("scheduling " + i);
//        return i;
//    }
//}

//record DogAdoptionSuggestion (int id,String name) {}