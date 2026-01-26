package com.englishroom.overhead.lesson.service.book;

import com.englishroom.overhead.lesson.model.LessonStep;
import com.englishroom.overhead.lesson.session.LessonSession;
import com.englishroom.overhead.lesson.util.TextUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;

public class BookService {
    
    public void openLessonBook(Player teacher, Optional<LessonSession> sessionOpt) {
        if (sessionOpt.isEmpty()) {
            teacher.sendMessage(ChatColor.RED + "אין שיעור פעיל.");
            return;
        }

        LessonSession session = sessionOpt.get();

        ItemStack bookItem = new ItemStack(Material.WRITTEN_BOOK);
        BookMeta book = (BookMeta) bookItem.getItemMeta();
        book.setTitle(ChatColor.GOLD + "שיעור: " + session.getLesson().getName());
        book.setAuthor(ChatColor.BLACK + "מערכת שיעורים");

        ArrayList<String> pages = new ArrayList<>();

        for (int i = 0; i < session.getLesson().getSteps().size(); i++) {
            LessonStep step = session.getLesson().getSteps().get(i);
            StringBuilder headerPage = new StringBuilder();

            String status = switch (session.getStepStatus(step.getStepId())) {
                case COMPLETED -> ChatColor.GREEN + "✅ ";
                case PARTIAL -> ChatColor.YELLOW + "🟡 ";
                default -> ChatColor.RED + "❌ ";
            };

            if (session.getCurrentStep() != null && step.getStepId() == session.getCurrentStep().getStepId()) {
                headerPage.append(ChatColor.GREEN).append("שלב נוכחי").append("\n\n");
            }

            headerPage.append(status).append(ChatColor.GOLD).append("שלב ").append(step.getStepId())
                    .append(": ").append(step.getStepName()).append("\n\n");
            headerPage.append(ChatColor.AQUA).append("סוג: ").append(ChatColor.BLACK)
                    .append(step.getStepType()).append("\n");
            headerPage.append(ChatColor.AQUA).append("פעולה: ").append(ChatColor.BLACK)
                    .append(step.getStepAction()).append("\n");
            headerPage.append(ChatColor.AQUA).append("טיימר: ").append(ChatColor.BLACK)
                    .append(step.getStepTimer()).append("\n\n");

            pages.add(headerPage.toString());

            List<String> contentPages = TextUtils.splitTextIntoPages(ChatColor.BLACK + step.getDisplayText(), 256);
            pages.addAll(contentPages);
            session.setStepPageCount(step.getStepId(), 1 + contentPages.size());
        }

        book.setPages(pages);
        bookItem.setItemMeta(book);
        teacher.openBook(bookItem);
    }
}

