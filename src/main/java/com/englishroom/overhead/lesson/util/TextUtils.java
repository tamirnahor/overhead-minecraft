package com.englishroom.overhead.lesson.util;

import java.util.ArrayList;
import java.util.List;

public final class TextUtils {
    public static final int DEFAULT_PAGE_CHARS = 256;
    public static final int PAGE_BREAK_BUFFER = 10;

    private TextUtils() {
    }

    public static List<String> splitTextIntoPages(String text, int maxCharsPerPage) {
        ArrayList<String> pages = new ArrayList<String>();
        String[] lines = text.split("\n");
        StringBuilder currentPage = new StringBuilder();
        for (String line : lines) {
            if (currentPage.length() + line.length() + 1 > maxCharsPerPage) {
                if (currentPage.length() > 0) {
                    pages.add(currentPage.toString());
                    currentPage = new StringBuilder();
                }
                if (line.length() > maxCharsPerPage) {
                    String[] parts;
                    for (String part : parts = line.split("(?<=\\G.{" + (maxCharsPerPage - 10) + "})")) {
                        if (currentPage.length() + part.length() > maxCharsPerPage) {
                            pages.add(currentPage.toString());
                            currentPage = new StringBuilder(part);
                            continue;
                        }
                        currentPage.append(part);
                    }
                    continue;
                }
                currentPage.append(line);
                continue;
            }
            if (currentPage.length() > 0) {
                currentPage.append("\n");
            }
            currentPage.append(line);
        }
        if (currentPage.length() > 0) {
            pages.add(currentPage.toString());
        }
        return pages;
    }
}

