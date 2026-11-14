package org.example.service;

import org.example.entity.Supplier;
import org.example.repository.OperationRepository;
import org.example.repository.SupplierRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SupplierService {

    private final SupplierRepository supplierRepository;
    private final OperationRepository operationRepository;

    public List<Supplier> getAllSuppliers() {
        return supplierRepository.findAll();
    }

    public Supplier getSupplierById(Long id) {
        return supplierRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Поставщик не найден"));
    }

    public void saveSupplier(Supplier supplier) {
        supplierRepository.save(supplier);
    }

    public void deleteSupplier(Long id) {
        if (operationRepository.existsBySupplierId(id)) {
            throw new IllegalArgumentException("Нельзя удалить поставщика: от него уже были поступления");
        }
        supplierRepository.deleteById(id);
    }
}
