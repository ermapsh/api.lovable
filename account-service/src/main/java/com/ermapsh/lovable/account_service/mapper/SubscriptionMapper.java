package com.ermapsh.lovable.account_service.mapper;

import com.ermapsh.lovable.account_service.dto.subscription.SubscriptionResponse;
import com.ermapsh.lovable.account_service.entity.Plan;
import com.ermapsh.lovable.account_service.entity.Subscription;
import com.ermapsh.lovable.common_lib.dto.PlanDto;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface SubscriptionMapper {

    SubscriptionResponse toSubscriptionResponse(Subscription subscription);

    PlanDto toPlanResponse(Plan plan);
}
