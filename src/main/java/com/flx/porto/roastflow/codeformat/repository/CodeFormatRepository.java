package com.flx.porto.roastflow.codeformat.repository;

import com.flx.porto.roastflow.codeformat.common.CodeType;
import com.flx.porto.roastflow.codeformat.model.CodeFormat;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CodeFormatRepository extends JpaRepository<CodeFormat, CodeType> {
}
