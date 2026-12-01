package example.library.repository;

import example.library.domain.Loan;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Optional;


@Repository
public interface LoanRepository extends JpaRepository<Loan, Long> {

    /* {'v2_extension': 'MAX', 'number_field': 'id', 'by_fields': ['borrower']} */
    @Query("SELECT MAX(a.id) FROM Loan a WHERE a.borrower = :borrower")
    Long findMaxIdByBorrower(String borrower);

    /* {'v2_extension': 'FIND_ONE_BY', 'by_fields': ['borrower'], 'optional': True} */
    Optional<Loan> findByBorrower(String borrower);

    /* {'v2_extension': 'FIND_FIRST_BY', 'order_by': [{'field': 'id', 'direction': 'desc'}], 'optional': True} */
    Optional<Loan> findFirstByOrderByIdDesc();

    /* {'v2_extension': 'EXISTS_BY', 'by_fields': ['borrower']} */
    boolean existsByBorrower(String borrower);

    /* {'v2_extension': 'COUNT_BY', 'is_not_nulls': ['borrower']} */
    long countByBorrowerIsNotNull();

    /* {'v2_extension': 'DELETE_BY', 'is_nulls': ['borrower']} */
    long deleteByBorrowerIsNull();

}
