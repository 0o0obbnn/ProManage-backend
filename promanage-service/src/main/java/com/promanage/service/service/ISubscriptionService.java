package com.promanage.service.service;

import com.promanage.service.entity.Subscription;

import java.util.List;

public interface ISubscriptionService {
    List<Subscription> listSubscriptions(Long userId);
    Subscription createSubscription(Subscription subscription);
    Subscription updateSubscription(Long id, Subscription subscription);
    void deleteSubscription(Long id, Long userId);
}
