package example.library.service;

import example.library.domain.Loan;
import example.library.repository.LoanRepository;
import example.library.resource.LoanResponse;
import example.library.support.CollectionUtils;
import example.library.support.PaginationHelper;
import example.library.support.ResponseField;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;


@Service
@Transactional
@Slf4j
@RequiredArgsConstructor
public class LoanSharedServiceImpl implements LoanSharedService {

    private final LoanRepository loanRepository;
    private final PaginationHelper<Loan, LoanResponse> paginationHelper = new PaginationHelper<>();

    @Override
    public Loan save(Loan loan) {
        return loanRepository.save(loan);     
    }

    @Override
    public List<Loan> saveAll(List<Loan> loanList) {
        return loanRepository.saveAll(loanList);
    }

    private List<LoanResponse> getLoanResponseList(Collection<Loan> loanCollection, ResponseField responseField) {
        List<LoanResponse> loanResponseList = new ArrayList<>();
        if (CollectionUtils.isNotEmpty(loanCollection)) {
            loanCollection.forEach(loan -> loanResponseList.add(new LoanResponse(loan, responseField)));
        }
        return loanResponseList;
    }

}
