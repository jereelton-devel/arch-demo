package com.huntercodexs.cinegate.partnersimulator.demo;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Injected faults of this instance (spec 022), in memory: at most one per operation.
 */
@Component
public class FaultRegistry {

    private final Map<FaultOperation, Fault> faults = new ConcurrentHashMap<>();

    public void put(Fault fault) {
        faults.put(fault.operation(), fault);
    }

    public List<Fault> list() {
        List<Fault> list = new ArrayList<>();
        for (FaultOperation operation : FaultOperation.values()) {
            Fault fault = faults.get(operation);
            if (fault != null && !fault.exhausted()) {
                list.add(fault);
            }
        }
        return list;
    }

    public void clear() {
        faults.clear();
    }

    public void clear(FaultOperation operation) {
        faults.remove(operation);
    }

    /** The fault to apply to this call of the operation (one of its times is used), if any. */
    public Optional<Fault> take(FaultOperation operation) {
        Fault fault = faults.get(operation);
        if (fault == null) {
            return Optional.empty();
        }
        if (!fault.consume()) {
            faults.remove(operation, fault);
            return Optional.empty();
        }
        return Optional.of(fault);
    }
}
