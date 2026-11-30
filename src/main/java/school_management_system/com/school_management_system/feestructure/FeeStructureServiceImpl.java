package school_management_system.com.school_management_system.feestructure;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;

import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.common.response.Paging;
import school_management_system.com.school_management_system.enrollment.TermSummary;
import school_management_system.com.school_management_system.term.Term;
import school_management_system.com.school_management_system.term.TermNotFoundException;
import school_management_system.com.school_management_system.term.TermRepository;

@Service
public class FeeStructureServiceImpl implements FeeStructureService {

    private final FeeStructureRepository feeStructureRepository;
    private final TermRepository termRepository;

    public FeeStructureServiceImpl(FeeStructureRepository feeStructureRepository, TermRepository termRepository) {
        this.feeStructureRepository = feeStructureRepository;
        this.termRepository = termRepository;
    }

    @Override
    @Transactional
    public FeeStructureResponse create(FeeStructureRequest request) {
        FeeStructure feeStructure = new FeeStructure();
        feeStructure.setGradeLevel(request.getGradeLevel());
        feeStructure.setTerm(findTerm(request.getTermId()));
        feeStructure.setDescription(request.getDescription());
        feeStructure.setAmount(request.getAmount());

        FeeStructure saved = feeStructureRepository.save(feeStructure);
        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public FeeStructureResponse getById(Long id) {
        return toResponse(findFeeStructure(id));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<FeeStructureResponse> getAll(int page, int size) {
        Page<FeeStructure> feeStructurePage = feeStructureRepository.findAll(Paging.of(page, size, Sort.by("id")));
        Page<FeeStructureResponse> responsePage = feeStructurePage.map(this::toResponse);
        return PageResponse.from(responsePage);
    }

    @Override
    @Transactional
    public FeeStructureResponse update(Long id, FeeStructureRequest request) {
        FeeStructure feeStructure = findFeeStructure(id);
        feeStructure.setGradeLevel(request.getGradeLevel());
        feeStructure.setTerm(findTerm(request.getTermId()));
        feeStructure.setDescription(request.getDescription());
        feeStructure.setAmount(request.getAmount());

        FeeStructure saved = feeStructureRepository.save(feeStructure);
        return toResponse(saved);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        feeStructureRepository.deleteById(id);
    }

    //   ========================= Private Helper Methods ========================

    private FeeStructure findFeeStructure(Long id) {
        return feeStructureRepository.findById(id)
                .orElseThrow(() -> new FeeStructureNotFoundException(id));
    }

    private Term findTerm(Long termId) {
        return termRepository.findById(termId)
                .orElseThrow(() -> new TermNotFoundException(termId));
    }

    private FeeStructureResponse toResponse(FeeStructure feeStructure) {
        FeeStructureResponse response = new FeeStructureResponse();
        response.setId(feeStructure.getId());
        response.setGradeLevel(feeStructure.getGradeLevel());

        Term term = feeStructure.getTerm();
        response.setTerm(new TermSummary(term.getId(), term.getName()));

        response.setDescription(feeStructure.getDescription());
        response.setAmount(feeStructure.getAmount());
        return response;
    }
}
