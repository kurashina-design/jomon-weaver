package example.library.resource;

import com.fasterxml.jackson.annotation.JsonInclude;
import example.library.domain.Zine;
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
public class ZineResponse extends AbstractEntityResponse {

    private static final Set<String> IGNORE_PROPERTY_SET = Set.of();

    public ZineResponse() {};

    public ZineResponse(Zine zine) {
        rawConstructor(zine);
    }

    private void rawConstructor(Zine zine) {
        BeanUtils.copyProperties(zine, this, IGNORE_PROPERTY_SET);
    }

    public ZineResponse(Zine zine, ResponseField responseField) {;
        if (ResponseFieldUtils.isEmpty(responseField)) {
            rawConstructor(zine);
            return;
        }
        Set<String> rootFields = responseField.getRootFields();
        if (CollectionUtils.isNotEmpty(rootFields)) {
            rootFieldsConstructor(zine, rootFields);
        }
    }
    private void rootFieldsConstructor(Zine zine, Collection<String> rootFields) {
        if (rootFields.contains("ALL")) {
            rawConstructor(zine);
        } else {
            BeanUtils.copySpecificProperties(zine, this, rootFields, IGNORE_PROPERTY_SET);
        }
    }

    private Long key;

    private String title;

    private String summary;

    private Integer issue;

}
