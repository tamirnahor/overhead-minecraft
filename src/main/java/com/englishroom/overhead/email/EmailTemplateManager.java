package com.englishroom.overhead.email;

import org.bukkit.plugin.Plugin;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Manages email HTML templates with variable substitution.
 * 
 * Templates are loaded from resources/email_templates/ folder.
 * Supports simple variable replacement: {{variable_name}} -> value
 * 
 * Usage:
 *   Map<String, String> vars = Map.of("player_name", "יונתן", "username", "YonatanGamer");
 *   String html = emailTemplateManager.render("welcome", vars);
 */
public class EmailTemplateManager {
    
    private final Plugin plugin;
    private final Logger logger;
    
    // Cache loaded templates
    private final Map<String, String> templateCache = new ConcurrentHashMap<>();
    
    // Pattern for {{variable}} replacement
    private static final Pattern VARIABLE_PATTERN = Pattern.compile("\\{\\{([a-zA-Z_][a-zA-Z0-9_]*)\\}\\}");
    
    public EmailTemplateManager(Plugin plugin) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
    }
    
    /**
     * Load all templates from resources on startup.
     */
    public void loadTemplates() {
        loadTemplate("welcome");
        loadTemplate("excellence");
        logger.info("EmailTemplateManager: Loaded " + templateCache.size() + " email templates");
    }
    
    /**
     * Load a single template from resources.
     */
    private void loadTemplate(String templateName) {
        String resourcePath = "email_templates/" + templateName + ".html";
        
        try (InputStream is = plugin.getResource(resourcePath)) {
            if (is == null) {
                logger.warning("Email template not found: " + resourcePath);
                return;
            }
            
            String content = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))
                    .lines()
                    .collect(Collectors.joining("\n"));
            
            templateCache.put(templateName, content);
            logger.info("Loaded email template: " + templateName);
            
        } catch (IOException e) {
            logger.warning("Failed to load email template " + templateName + ": " + e.getMessage());
        }
    }
    
    /**
     * Render a template with variable substitution.
     * 
     * @param templateName The template name (without .html extension)
     * @param variables Map of variable names to values
     * @return Rendered HTML string, or null if template not found
     */
    public String render(String templateName, Map<String, String> variables) {
        String template = templateCache.get(templateName);
        if (template == null) {
            logger.warning("Template not found: " + templateName);
            return null;
        }
        
        // Replace all {{variable}} occurrences
        StringBuffer result = new StringBuffer();
        Matcher matcher = VARIABLE_PATTERN.matcher(template);
        
        while (matcher.find()) {
            String varName = matcher.group(1);
            String value = variables.getOrDefault(varName, "");
            // Escape special regex replacement characters
            matcher.appendReplacement(result, Matcher.quoteReplacement(value));
        }
        matcher.appendTail(result);
        
        return result.toString();
    }
    
    /**
     * Get the email subject for a template type.
     * 
     * @param templateName The template name
     * @param variables Variables for subject substitution
     * @return The email subject line
     */
    public String getSubject(String templateName, Map<String, String> variables) {
        String subject = switch (templateName) {
            case "welcome" -> "ברוכים הבאים למסע האומץ! - {{overhead_name}}";
            case "excellence" -> "{{overhead_name}} הצטיין/ה בשיעור! 🌟";
            default -> "הודעה מ-Future Academy";
        };
        
        // Replace variables in subject
        for (Map.Entry<String, String> entry : variables.entrySet()) {
            subject = subject.replace("{{" + entry.getKey() + "}}", entry.getValue());
        }
        
        return subject;
    }
    
    /**
     * Check if a template exists.
     */
    public boolean hasTemplate(String templateName) {
        return templateCache.containsKey(templateName);
    }
    
    /**
     * Reload all templates (useful for development).
     */
    public void reloadTemplates() {
        templateCache.clear();
        loadTemplates();
    }
}

