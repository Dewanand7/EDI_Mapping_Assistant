package com.example.edimapping;

import java.util.List;

public record X12Segment(String id, List<String> elements) {
    public String element(int oneBasedPosition) {
        int index = oneBasedPosition - 1;
        if (index < 0 || index >= elements.size()) {
            return "";
        }
        return elements.get(index);
    }
}
