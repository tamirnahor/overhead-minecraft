package com.englishroom.overhead.chatbot.repository;

import com.englishroom.overhead.chatbot.model.ChatbotAnswer;
import com.englishroom.overhead.chatbot.model.ChatbotConfig;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * Repository for loading and managing chatbot configurations from YAML files.
 * Each chatbot is stored as a separate .yml file in plugins/OverheadCursor/chatbots/
 */
public class ChatbotRepository {
    private static final String CHATBOTS_FOLDER = "chatbots";
    
    private final Plugin plugin;
    private final Logger logger;
    private final File chatbotsFolder;
    private final Map<String, ChatbotConfig> chatbots = new ConcurrentHashMap<>();

    public ChatbotRepository(Plugin plugin) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
        this.chatbotsFolder = new File(plugin.getDataFolder(), CHATBOTS_FOLDER);
    }

    /**
     * Initialize the repository - create folder and load all chatbots.
     */
    public void load() {
        ensureChatbotsFolder();
        loadAllChatbots();
    }

    /**
     * Reload all chatbot configurations.
     */
    public void reload() {
        chatbots.clear();
        loadAllChatbots();
    }

    /**
     * Ensure the chatbots folder exists.
     */
    private void ensureChatbotsFolder() {
        if (!chatbotsFolder.exists()) {
            if (chatbotsFolder.mkdirs()) {
                logger.info("Created chatbots folder: " + chatbotsFolder.getPath());
                createExampleChatbot();
            } else {
                logger.warning("Failed to create chatbots folder: " + chatbotsFolder.getPath());
            }
        }
    }

    /**
     * Create an example chatbot file for reference.
     */
    private void createExampleChatbot() {
        File exampleFile = new File(chatbotsFolder, "pick_main_program_goal.yml");
        if (exampleFile.exists()) {
            return;
        }

        YamlConfiguration config = new YamlConfiguration();
        config.set("chat_id", "pick_main_program_goal");
        config.set("chat_label", "בחרו את המטרה הראשית שלכם לתוכנית");
        config.set("chat_description", "כל אחד בוחר מבין האפשרויות את הדבר שהכי בא לו לפתח בעצמו במהלך מסע האומץ שלכם בחיים האמיתיים. תבחרו דבר שבאמת חשוב לכם");
        config.set("chat_prompt", "you are a friendly assistant for young kids ages 7-12 and you help them develop their self confidence by answering their goal setting as a caring teacher that uses emojis and playful response to tell them what they need to improve on their goal setting. they pick an important social challenge and you need to tell them they need to try and be more specific for one chat message, and on the next response tell them they did a good job and they can get the points!");
        config.set("follow_up_question", "ספרו לי קצת יותר על המטרה שלכם - למה זה חשוב לכם ומתי הייתם רוצים להצליח בזה?");
        config.set("retry_count", 2);
        config.set("cc", 20);

        // Answer 1: Public Speaking
        config.set("answers.public_speaking.label", "לדבר מול קהל");
        config.set("answers.public_speaking.description", "להצליח לדבר בביטחון רב מול אנשים זרים וקהל רחב. מתאים למי שרוצה להיות מנהיג ולהוביל חברתית.");
        config.set("answers.public_speaking.item", "BOOK");

        // Answer 2: Facing Bullies
        config.set("answers.facing_bullies.label", "להתמודד מול ביריונים");
        config.set("answers.facing_bullies.description", "לדעת איך להתגבר על הצקות של ילדים אחרים באסרטיביות. מתאים רק למי שעובר הצקה/חרם מילדים אחרים.");
        config.set("answers.facing_bullies.item", "SHIELD");

        // Answer 3: Making Friends
        config.set("answers.making_friends.label", "ליצור חברויות חדשות");
        config.set("answers.making_friends.description", "להתחבר עם ילדים חדשים ולהרחיב את מעגל החברים. מתאים למי שמרגיש בודד או רוצה להכיר יותר אנשים.");
        config.set("answers.making_friends.item", "GOLDEN_APPLE");

        // Answer 4: Self Confidence
        config.set("answers.self_confidence.label", "להאמין בעצמי יותר");
        config.set("answers.self_confidence.description", "לפתח ביטחון עצמי ולהפסיק לפחד מטעויות. מתאים למי שמרגיש שהוא לא מספיק טוב.");
        config.set("answers.self_confidence.item", "DIAMOND");

        // Answer 5: Managing Emotions
        config.set("answers.managing_emotions.label", "לשלוט ברגשות שלי");
        config.set("answers.managing_emotions.description", "ללמוד להירגע כשאני כועס או עצבני ולחשוב לפני שאני פועל. מתאים למי שמתפרץ בקלות.");
        config.set("answers.managing_emotions.item", "HEART_OF_THE_SEA");

        try {
            config.save(exampleFile);
            logger.info("Created example chatbot file: " + exampleFile.getName());
        } catch (IOException e) {
            logger.warning("Failed to create example chatbot file: " + e.getMessage());
        }
    }

    /**
     * Load all chatbot files from the chatbots folder.
     */
    private void loadAllChatbots() {
        File[] files = chatbotsFolder.listFiles((dir, name) -> name.endsWith(".yml") || name.endsWith(".yaml"));
        if (files == null || files.length == 0) {
            logger.info("No chatbot files found in " + chatbotsFolder.getPath());
            return;
        }

        int loaded = 0;
        for (File file : files) {
            ChatbotConfig config = loadChatbotFile(file);
            if (config != null) {
                chatbots.put(config.getChatId(), config);
                loaded++;
            }
        }

        logger.info("Loaded " + loaded + " chatbot configuration(s)");
    }

    /**
     * Load a single chatbot configuration from a YAML file.
     */
    private ChatbotConfig loadChatbotFile(File file) {
        try {
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
            
            ChatbotConfig config = new ChatbotConfig();
            config.setChatId(yaml.getString("chat_id"));
            config.setChatLabel(yaml.getString("chat_label", ""));
            config.setChatDescription(yaml.getString("chat_description", ""));
            config.setChatPrompt(yaml.getString("chat_prompt", ""));
            config.setFollowUpQuestion(yaml.getString("follow_up_question", "ספרו לי עוד על הבחירה שלכם"));
            config.setRetryCount(yaml.getInt("retry_count", 2));
            config.setCc(yaml.getInt("cc", 10));

            if (config.getChatId() == null || config.getChatId().isEmpty()) {
                logger.warning("Chatbot file " + file.getName() + " missing chat_id, skipping");
                return null;
            }

            // Load answers
            ConfigurationSection answersSection = yaml.getConfigurationSection("answers");
            if (answersSection != null) {
                List<ChatbotAnswer> answers = new ArrayList<>();
                for (String answerId : answersSection.getKeys(false)) {
                    ConfigurationSection answerSection = answersSection.getConfigurationSection(answerId);
                    if (answerSection != null) {
                        ChatbotAnswer answer = new ChatbotAnswer();
                        answer.setAnswerId(answerId);
                        answer.setLabel(answerSection.getString("label", answerId));
                        answer.setDescription(answerSection.getString("description", ""));
                        
                        String itemName = answerSection.getString("item", "WHITE_WOOL");
                        try {
                            answer.setItem(Material.valueOf(itemName.toUpperCase()));
                        } catch (IllegalArgumentException e) {
                            logger.warning("Invalid item '" + itemName + "' in chatbot " + config.getChatId() + ", using WHITE_WOOL");
                            answer.setItem(Material.WHITE_WOOL);
                        }
                        
                        answers.add(answer);
                    }
                }
                config.setAnswers(answers);
            }

            return config;
        } catch (Exception e) {
            logger.warning("Failed to load chatbot file " + file.getName() + ": " + e.getMessage());
            return null;
        }
    }

    /**
     * Get a chatbot configuration by its ID.
     */
    public Optional<ChatbotConfig> getChatbot(String chatId) {
        return Optional.ofNullable(chatbots.get(chatId));
    }

    /**
     * Get all available chatbot IDs.
     */
    public List<String> getAllChatIds() {
        return new ArrayList<>(chatbots.keySet());
    }

    /**
     * Check if a chatbot exists.
     */
    public boolean chatbotExists(String chatId) {
        return chatbots.containsKey(chatId);
    }

    /**
     * Get the chatbots folder.
     */
    public File getChatbotsFolder() {
        return chatbotsFolder;
    }
}

