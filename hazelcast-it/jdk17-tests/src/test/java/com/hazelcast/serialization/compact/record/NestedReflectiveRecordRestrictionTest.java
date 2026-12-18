/*
 * Copyright (c) 2008-2022, Hazelcast, Inc. All Rights Reserved.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.hazelcast.serialization.compact.record;

import com.hazelcast.client.test.TestHazelcastFactory;
import com.hazelcast.config.Config;
import com.hazelcast.config.JavaSerializationFilterConfig;
import com.hazelcast.core.HazelcastInstance;
import com.hazelcast.internal.serialization.impl.compact.NestedReflectiveRestrictionTest.IntWrapper;
import com.hazelcast.internal.serialization.impl.compact.NestedReflectiveRestrictionTest.LongWrapper;
import com.hazelcast.internal.serialization.impl.compact.NestedReflectiveRestrictionTest.MyInterface;
import com.hazelcast.map.IMap;
import com.hazelcast.nio.serialization.genericrecord.GenericRecord;
import com.hazelcast.nio.serialization.genericrecord.GenericRecordBuilder;
import com.hazelcast.test.HazelcastSerialClassRunner;
import com.hazelcast.test.HazelcastTestSupport;
import com.hazelcast.test.annotation.QuickTest;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.experimental.categories.Category;
import org.junit.runner.RunWith;

import java.util.Map;

import static java.util.Map.entry;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The Java record case of upstream's {@code NestedReflectiveRestrictionTest}
 * ({@code testClientWritingRestrictedImplementationAndMemberReadingRecord}), moved here because Java records
 * need JDK 16+ and the core module is compiled for Java 8. The test, its helpers and the record are upstream's.
 */
@RunWith(HazelcastSerialClassRunner.class)
@Category(QuickTest.class)
public class NestedReflectiveRecordRestrictionTest {

    private final TestHazelcastFactory factory = new TestHazelcastFactory();

    private HazelcastInstance member;
    private HazelcastInstance client;

    @After
    public void cleanup() {
        factory.terminateAll();
    }

    @Before
    public void before() {
        member = factory.newHazelcastInstance(createConfig());
        client = factory.newHazelcastClient();
    }

    private Config createConfig() {
        Config config = HazelcastTestSupport.smallInstanceConfigWithoutJetAndMetrics();
        JavaSerializationFilterConfig filter = new JavaSerializationFilterConfig();
        filter.getBlacklist().addClasses(IntWrapper.class.getName());
        config.getSerializationConfig().getCompactSerializationConfig().setZeroConfigFilter(filter);
        return config;
    }

    @Test
    public void testClientWritingRestrictedImplementationAndMemberReadingRecord() {
        testClientWritingRestrictedImplementationAndMemberReadingImpl(
                entry(new TestRecordDto(new IntWrapper(6), "xyz"), intWrapperGenericRecord(TestRecordDto.class, "xyz", 6)),
                new TestRecordDto(new LongWrapper(7), "abc"));
    }

    private <T> void testClientWritingRestrictedImplementationAndMemberReadingImpl(Map.Entry<T, GenericRecord> restrictedPair,
                                                                                   T unrestrictedObject) {
        IMap<Integer, Object> clientMap = client.getMap("map");
        IMap<Integer, Object> memberMap = member.getMap("map");

        clientMap.set(0, unrestrictedObject);
        assertThat(memberMap.get(0)).isEqualTo(unrestrictedObject);
        assertThat(clientMap.get(0)).isEqualTo(unrestrictedObject);

        clientMap.set(1, restrictedPair.getKey());
        assertThat(clientMap.get(1)).isEqualTo(restrictedPair.getKey());

        assertThat(memberMap.get(0)).isEqualTo(unrestrictedObject);
        // We can read the restricted object to GenericRecord
        assertThat(memberMap.get(1)).isEqualTo(restrictedPair.getValue());

        // We can still read unrestricted objects as expected
        assertThat(memberMap.get(0)).isEqualTo(unrestrictedObject);

        assertThat(clientMap.get(0)).isEqualTo(unrestrictedObject);
        assertThat(clientMap.get(1)).isEqualTo(restrictedPair.getKey());
    }

    private GenericRecord intWrapperGenericRecord(Class<?> topClazz, String otherField, int n) {
        GenericRecord subRecord = GenericRecordBuilder.compact(IntWrapper.class.getName()).setInt32("n", n).build();
        return GenericRecordBuilder.compact(topClazz.getName()).setString("otherField", otherField)
                                   .setGenericRecord("wrapped", subRecord).build();
    }

    public record TestRecordDto(MyInterface wrapped, String otherField) {
    }
}
