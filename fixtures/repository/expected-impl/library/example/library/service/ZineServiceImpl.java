package example.library.service;

import example.library.domain.Zine;
import example.library.repository.ZineRepository;
import example.library.resource.ZineResponse;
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
public class ZineServiceImpl implements ZineService {

    private final ZineRepository zineRepository;
    private final PaginationHelper<Zine, ZineResponse> paginationHelper = new PaginationHelper<>();

    @Override
    @Transactional(readOnly = true)
    public Pagination<ZineResponse> pagination(Pageable pageable, String query, List<String> fieldList) {
        ResponseField responseField = ResponseFieldUtils.build(fieldList);
        Page<Zine> page = zineRepository.fetchPage(pageable, query, query);
        return paginationHelper.get(page, query, responseField, getZineResponseList(page.getContent(), responseField));
    }

    @Override
    @Transactional(readOnly = true)
    public Pagination<ZineResponse> paginationByTitle(Pageable pageable, String title, List<String> fieldList) {
        ResponseField responseField = ResponseFieldUtils.build(fieldList);
        Page<Zine> page = zineRepository.fetchPageByTitle(pageable, title);
        return paginationHelper.get(page, null, responseField, getZineResponseList(page.getContent(), responseField));
    }

    @Override
    @Transactional(readOnly = true)
    public Pagination<ZineResponse> paginationByIssue(Pageable pageable, Integer issue, List<String> fieldList) {
        ResponseField responseField = ResponseFieldUtils.build(fieldList);
        Page<Zine> page = zineRepository.fetchPageByIssue(pageable, issue);
        return paginationHelper.get(page, null, responseField, getZineResponseList(page.getContent(), responseField));
    }

    @Override
    @Transactional(readOnly = true)
    public Pagination<ZineResponse> paginationByIssueAndTitle(Pageable pageable, Integer issue, String title, List<String> fieldList) {
        ResponseField responseField = ResponseFieldUtils.build(fieldList);
        Page<Zine> page = zineRepository.fetchPageByIssueAndTitle(pageable, issue, title);
        return paginationHelper.get(page, null, responseField, getZineResponseList(page.getContent(), responseField));
    }

    private List<ZineResponse> getZineResponseList(Collection<Zine> zineCollection, ResponseField responseField) {
        List<ZineResponse> zineResponseList = new ArrayList<>();
        if (CollectionUtils.isNotEmpty(zineCollection)) {
            zineCollection.forEach(zine -> zineResponseList.add(new ZineResponse(zine, responseField)));
        }
        return zineResponseList;
    }

}
