package example.library.service;

import example.library.domain.CollectionShelf;
import example.library.repository.CollectionShelfRepository;
import example.library.resource.CollectionShelfResponse;
import example.library.support.CollectionUtils;
import example.library.support.Pagination;
import example.library.support.PaginationHelper;
import example.library.support.ResponseField;
import example.library.support.ResponseFieldUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;


@Service
@Transactional
@Slf4j
@RequiredArgsConstructor
public class CollectionShelfServiceImpl implements CollectionShelfService {

    private final CollectionShelfRepository collectionShelfRepository;
    private final PaginationHelper<CollectionShelf, CollectionShelfResponse> paginationHelper = new PaginationHelper<>();

    @Override
    @Transactional(readOnly = true)
    public CollectionShelf findByLabel(String label) {
        return collectionShelfRepository.findByLabel(label);
    }

    @Override
    @Transactional(readOnly = true)
    public CollectionShelfResponse findByLabel(String label, List<String> fieldList) {
        ResponseField responseField = ResponseFieldUtils.build(fieldList);
        CollectionShelf collectionShelf = collectionShelfRepository.findByLabel(label);
        if (collectionShelf != null) {
            return new CollectionShelfResponse(collectionShelf, responseField);
        }
        return null;
    }

    @Override
    @Transactional(readOnly = true)
    public Pagination<CollectionShelfResponse> pagination(Pageable pageable, String query, List<String> fieldList) {
        ResponseField responseField = ResponseFieldUtils.build(fieldList);
        Page<CollectionShelf> page = collectionShelfRepository.fetchPage(pageable, query, query);
        return paginationHelper.get(page, query, responseField, getCollectionShelfResponseList(page.getContent(), responseField));
    }

    private List<CollectionShelfResponse> getCollectionShelfResponseList(Collection<CollectionShelf> collectionShelfCollection, ResponseField responseField) {
        List<CollectionShelfResponse> collectionShelfResponseList = new ArrayList<>();
        if (CollectionUtils.isNotEmpty(collectionShelfCollection)) {
            collectionShelfCollection.forEach(collectionShelf -> collectionShelfResponseList.add(new CollectionShelfResponse(collectionShelf, responseField)));
        }
        return collectionShelfResponseList;
    }

}
