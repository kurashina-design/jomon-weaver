package example.library.resource;

import com.fasterxml.jackson.annotation.JsonInclude;
import example.library.domain.LibraryBranch;
import jp.kurashina.commons.dto.ResponseField;
import jp.kurashina.commons.resource.AbstractEntityResponse;
import jp.kurashina.commons.util.BeanUtils;
import jp.kurashina.commons.util.CollectionUtils;
import jp.kurashina.commons.util.ResponseFieldUtils;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Set;


@Data
@EqualsAndHashCode(callSuper = true)
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public class LibraryBranchResponse extends AbstractEntityResponse {

    private static final Set<String> IGNORE_PROPERTY_SET = Set.of();

    public LibraryBranchResponse() {};

    public LibraryBranchResponse(LibraryBranch libraryBranch) {
        rawConstructor(libraryBranch);
    }

    private void rawConstructor(LibraryBranch libraryBranch) {
        BeanUtils.copyProperties(libraryBranch, this, IGNORE_PROPERTY_SET);
    }

    public LibraryBranchResponse(LibraryBranch libraryBranch, ResponseField responseField) {;
        if (ResponseFieldUtils.isEmpty(responseField)) {
            rawConstructor(libraryBranch);
            return;
        }
        Set<String> rootFields = responseField.getRootFields();
        if (CollectionUtils.isNotEmpty(rootFields)) {
            rootFieldsConstructor(libraryBranch, rootFields);
        }
    }
    private void rootFieldsConstructor(LibraryBranch libraryBranch, Collection<String> rootFields) {
        if (rootFields.contains("ALL")) {
            rawConstructor(libraryBranch);
        } else {
            BeanUtils.copySpecificProperties(libraryBranch, this, rootFields, IGNORE_PROPERTY_SET);
        }
    }

    private Long id;

    private String name;

    private LocalDate openedOn;

}
