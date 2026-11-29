package jp.kurashina.jomon;

import java.util.ArrayList;
import java.util.List;

final class FieldCombinations {
    private FieldCombinations() {
    }

    static List<List<String>> ofSize(List<String> values, int size) {
        var output = new ArrayList<List<String>>();
        collect(values, size, 0, new ArrayList<>(), output);
        return output;
    }

    private static void collect(List<String> values, int remaining, int start,
                                List<String> selected, List<List<String>> output) {
        if (remaining == 0) {
            output.add(List.copyOf(selected));
            return;
        }
        for (int index = start; index <= values.size() - remaining; index++) {
            selected.add(values.get(index));
            collect(values, remaining - 1, index + 1, selected, output);
            selected.removeLast();
        }
    }
}
