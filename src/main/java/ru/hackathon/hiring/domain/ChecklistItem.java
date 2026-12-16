package ru.hackathon.hiring.domain;

import java.util.List;

public record ChecklistItem(String itemCode, String itemName, boolean completed) {

    public static final List<ChecklistItem> INITIAL_ITEMS = List.of(
            new ChecklistItem("work_permit", "разрешение на работу", false),
            new ChecklistItem("visa", "виза", false),
            new ChecklistItem("housing", "жильё", false),
            new ChecklistItem("settlement", "первичное обустройство", false));

    public ChecklistItem withCompleted(boolean newCompleted) {
        return new ChecklistItem(itemCode, itemName, newCompleted);
    }
}
