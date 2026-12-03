package example.library.service;

import example.library.domain.LibraryBranch;
import example.library.repository.LibraryBranchRepository;
import example.library.resource.LibraryBranchResponse;
import jp.kurashina.commons.dto.ResponseField;
import jp.kurashina.commons.helper.PaginationHelper;
import jp.kurashina.commons.util.CollectionUtils;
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
public class LibraryBranchServiceImpl implements LibraryBranchService {

    private final LibraryBranchRepository libraryBranchRepository;
    private final PaginationHelper<LibraryBranch, LibraryBranchResponse> paginationHelper;

    @Override
    public String libraryName() {
        return "Library";
    }
    


    private List<LibraryBranchResponse> getLibraryBranchResponseList(Collection<LibraryBranch> libraryBranchCollection, ResponseField responseField) {
        List<LibraryBranchResponse> libraryBranchResponseList = new ArrayList<>();
        if (CollectionUtils.isNotEmpty(libraryBranchCollection)) {
            libraryBranchCollection.forEach(libraryBranch -> libraryBranchResponseList.add(new LibraryBranchResponse(libraryBranch, responseField)));
        }
        return libraryBranchResponseList;
    }

}
