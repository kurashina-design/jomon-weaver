package example.library.resource;

import com.fasterxml.jackson.annotation.JsonInclude;
import example.library.domain.Loan;
import jp.kurashina.commons.dto.ResponseField;
import jp.kurashina.commons.resource.AbstractEntityResponse;
import jp.kurashina.commons.util.BeanUtils;
import jp.kurashina.commons.util.CollectionUtils;
import jp.kurashina.commons.util.ResponseFieldUtils;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.Collection;
import java.util.Set;


@Data
@EqualsAndHashCode(callSuper = true)
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public class LoanResponse extends AbstractEntityResponse {

    private static final Set<String> IGNORE_PROPERTY_SET = Set.of();

    public LoanResponse() {};

    public LoanResponse(Loan loan) {
        rawConstructor(loan);
    }

    private void rawConstructor(Loan loan) {
        BeanUtils.copyProperties(loan, this, IGNORE_PROPERTY_SET);
    }

    public LoanResponse(Loan loan, ResponseField responseField) {;
        if (ResponseFieldUtils.isEmpty(responseField)) {
            rawConstructor(loan);
            return;
        }
        Set<String> rootFields = responseField.getRootFields();
        if (CollectionUtils.isNotEmpty(rootFields)) {
            rootFieldsConstructor(loan, rootFields);
        }
    }
    private void rootFieldsConstructor(Loan loan, Collection<String> rootFields) {
        if (rootFields.contains("ALL")) {
            rawConstructor(loan);
        } else {
            BeanUtils.copySpecificProperties(loan, this, rootFields, IGNORE_PROPERTY_SET);
        }
    }

    private Long id;

    private String borrower;

}
