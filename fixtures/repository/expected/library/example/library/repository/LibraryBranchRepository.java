package example.library.repository;

import example.library.domain.LibraryBranch;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;


@Repository
public interface LibraryBranchRepository extends JpaRepository<LibraryBranch, Long> {

    Optional<LibraryBranch> findFirstByName(String name);
    



}
