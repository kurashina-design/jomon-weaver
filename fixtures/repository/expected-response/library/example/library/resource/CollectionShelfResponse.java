package example.library.resource;

import com.fasterxml.jackson.annotation.JsonInclude;
import example.library.domain.CollectionShelf;
import example.library.support.AbstractEntityResponse;
import example.library.support.BeanUtils;
import example.library.support.CollectionUtils;
import example.library.support.ResponseField;
import example.library.support.ResponseFieldUtils;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.Collection;
import java.util.Set;


@Data
@EqualsAndHashCode(callSuper = true)
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public class CollectionShelfResponse extends AbstractEntityResponse {

    private static final Set<String> IGNORE_PROPERTY_SET = Set.of();

    public CollectionShelfResponse() {};

    public CollectionShelfResponse(CollectionShelf collectionShelf) {
        rawConstructor(collectionShelf);
    }

    private void rawConstructor(CollectionShelf collectionShelf) {
        BeanUtils.copyProperties(collectionShelf, this, IGNORE_PROPERTY_SET);
    }

    public CollectionShelfResponse(CollectionShelf collectionShelf, ResponseField responseField) {;
        if (ResponseFieldUtils.isEmpty(responseField)) {
            rawConstructor(collectionShelf);
            return;
        }
        Set<String> rootFields = responseField.getRootFields();
        if (CollectionUtils.isNotEmpty(rootFields)) {
            rootFieldsConstructor(collectionShelf, rootFields);
        }
    }
    private void rootFieldsConstructor(CollectionShelf collectionShelf, Collection<String> rootFields) {
        if (rootFields.contains("ALL")) {
            rawConstructor(collectionShelf);
        } else {
            BeanUtils.copySpecificProperties(collectionShelf, this, rootFields, IGNORE_PROPERTY_SET);
        }
    }

    private String zone;

    private String aisle;

    private String label;

    private Long id;

}
