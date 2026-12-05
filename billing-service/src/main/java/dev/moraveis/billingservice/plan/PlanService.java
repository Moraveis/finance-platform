package dev.moraveis.billingservice.plan;

import jakarta.transaction.Transactional;
import lombok.NonNull;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class PlanService {

    private final PlanRepository planRepository;

    public PlanService(PlanRepository planRepository) {
        this.planRepository = planRepository;
    }

    public PlanResponse findById(UUID id) {
        return PlanResponse.from(findByIdOrThrow(id));
    }

    public Page<PlanResponse> findAll(Pageable pageable) {
        return planRepository.findAll(pageable).map(PlanResponse::from);
    }

    private @NonNull Plan findByIdOrThrow(UUID id) {
        return planRepository.findById(id).orElseThrow(() -> new PlanNotFoundException("Plan with id " + id + " not found"));
    }

    @Transactional(rollbackOn = Exception.class)
    public PlanResponse createPlan(CreatePlanRequest request) {
        return PlanResponse.from(planRepository.saveAndFlush(new Plan(request.name(), request.priceAmount(), request.currency(), request.billingPeriod())));
    }

}
