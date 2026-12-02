package example.library.service;

import example.library.domain.Loan;

import java.util.List;


public interface LoanSharedService {

    Loan save(Loan loan);

    List<Loan> saveAll(List<Loan> loanList);

}
