package example.library.repository;

import example.library.domain.LibraryBranch;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;


@Repository
public interface LibraryBranchRepository extends JpaRepository<LibraryBranch, Long> {

    Optional<LibraryBranch> findFirstByName(String name);
    
    @Query("SELECT a FROM LibraryBranch a WHERE a.openedOn = :openedOn")
    List<LibraryBranch> findAllOpenedOn(LocalDate openedOn, Sort sort);
    



}
