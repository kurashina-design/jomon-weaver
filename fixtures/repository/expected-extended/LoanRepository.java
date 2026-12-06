package example.library.repository;

import example.library.domain.Loan;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Optional;


@Repository
public interface LoanRepository extends JpaRepository<Loan, Long> {

    @Query("SELECT MAX(a.id) FROM Loan a WHERE a.borrower = :borrower")
    Long findMaxIdByBorrower(String borrower);

    Optional<Loan> findByBorrower(String borrower);

    Optional<Loan> findFirstByOrderByIdDesc();

    boolean existsByBorrower(String borrower);

    long countByBorrowerIsNotNull();

    long deleteByBorrowerIsNull();

}
