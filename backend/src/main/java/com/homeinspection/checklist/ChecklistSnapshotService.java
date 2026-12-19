package com.homeinspection.checklist;

import com.homeinspection.common.id.IdPrefix;
import com.homeinspection.common.id.PrefixedIdGenerator;
import com.homeinspection.inspections.InspectionEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
public class ChecklistSnapshotService {

    private final ChecklistTemplateLoader templateLoader;
    private final InspectionSectionRepository sectionRepository;
    private final InspectionItemRepository itemRepository;
    private final PrefixedIdGenerator idGenerator;

    public ChecklistSnapshotService(
            ChecklistTemplateLoader templateLoader,
            InspectionSectionRepository sectionRepository,
            InspectionItemRepository itemRepository,
            PrefixedIdGenerator idGenerator
    ) {
        this.templateLoader = templateLoader;
        this.sectionRepository = sectionRepository;
        this.itemRepository = itemRepository;
        this.idGenerator = idGenerator;
    }

    @Transactional
    public void snapshotForInspection(InspectionEntity inspection, Instant now) {
        ChecklistTemplate template = templateLoader.template();
        List<InspectionSectionEntity> sections = new ArrayList<>();
        List<InspectionItemEntity> items = new ArrayList<>();

        for (ChecklistTemplate.TemplateSection templateSection : template.sections()) {
            InspectionSectionEntity section = new InspectionSectionEntity(
                    idGenerator.generate(IdPrefix.SEC),
                    inspection,
                    templateSection.sectionKey(),
                    templateSection.title(),
                    templateSection.sortOrder(),
                    templateSection.descriptorSchema(),
                    now
            );
            sections.add(section);

            for (ChecklistTemplate.TemplateItem templateItem : templateSection.items()) {
                items.add(new InspectionItemEntity(
                        idGenerator.generate(IdPrefix.ITM),
                        section,
                        templateItem.title(),
                        templateItem.sortOrder(),
                        false,
                        now
                ));
            }
        }

        sectionRepository.saveAll(sections);
        itemRepository.saveAll(items);
    }
}