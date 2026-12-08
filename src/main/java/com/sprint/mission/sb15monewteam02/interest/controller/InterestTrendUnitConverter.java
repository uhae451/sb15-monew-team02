package com.sprint.mission.sb15monewteam02.interest.controller;

import com.sprint.mission.sb15monewteam02.interest.dto.InterestTrendUnit;
import org.springframework.core.convert.converter.Converter;
import org.springframework.stereotype.Component;

// 쿼리 파라미터 unit(1d, 7d)을 InterestTrendUnit으로 변환. 잘못된 값은 400(CMN_002)
@Component
public class InterestTrendUnitConverter implements Converter<String, InterestTrendUnit> {

    @Override
    public InterestTrendUnit convert(String source) {
        return InterestTrendUnit.from(source);
    }
}
