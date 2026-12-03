package example.library.resource;

import com.fasterxml.jackson.annotation.JsonInclude;
import example.library.domain.Publisher;
import jp.kurashina.commons.dto.ResponseField;
import jp.kurashina.commons.resource.AbstractEntityResponse;
import jp.kurashina.commons.util.BeanUtils;
import jp.kurashina.commons.util.CollectionUtils;
import jp.kurashina.commons.util.ResponseFieldUtils;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.Collection;
import java.util.Set;
import java.util.UUID;


@Data
@EqualsAndHashCode(callSuper = true)
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public class PublisherResponse extends AbstractEntityResponse {

    private static final Set<String> IGNORE_PROPERTY_SET = Set.of();

    public PublisherResponse() {};

    public PublisherResponse(Publisher publisher) {
        rawConstructor(publisher);
    }

    private void rawConstructor(Publisher publisher) {
        BeanUtils.copyProperties(publisher, this, IGNORE_PROPERTY_SET);
    }

    public PublisherResponse(Publisher publisher, ResponseField responseField) {;
        if (ResponseFieldUtils.isEmpty(responseField)) {
            rawConstructor(publisher);
            return;
        }
        Set<String> rootFields = responseField.getRootFields();
        if (CollectionUtils.isNotEmpty(rootFields)) {
            rootFieldsConstructor(publisher, rootFields);
        }
    }
    private void rootFieldsConstructor(Publisher publisher, Collection<String> rootFields) {
        if (rootFields.contains("ALL")) {
            rawConstructor(publisher);
        } else {
            BeanUtils.copySpecificProperties(publisher, this, rootFields, IGNORE_PROPERTY_SET);
        }
    }

    private Long id;

    private String name;

    private String country;

    private String retiredAt;

    private String imprint;

    private UUID catalogCode;

}
