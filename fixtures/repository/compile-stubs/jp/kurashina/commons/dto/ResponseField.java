package jp.kurashina.commons.dto;

import java.util.Set;

public interface ResponseField {
    Set<String> getRootFields();
    Set<String> getNestedFieldKeySet();
    ResponseField getNestedField(String key);
    boolean containsAll(String... fields);
}
