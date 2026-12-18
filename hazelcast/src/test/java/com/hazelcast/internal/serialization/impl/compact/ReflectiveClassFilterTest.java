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

package com.hazelcast.internal.serialization.impl.compact;

import com.hazelcast.config.CompactSerializationConfig;
import com.hazelcast.internal.serialization.impl.ExtraReflectiveCompactSerializationRestrictions;
import com.hazelcast.test.HazelcastParallelClassRunner;
import com.hazelcast.test.annotation.ParallelJVMTest;
import com.hazelcast.test.annotation.QuickTest;
import org.junit.Test;
import org.junit.experimental.categories.Category;
import org.junit.runner.RunWith;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Not from upstream. Covers the Java 8 adaptation in {@link ReflectiveClassFilter#isRestricted(Class)}: upstream
 * restricts classes whose package is null, which on Java 8 includes classes in the default package.
 */
@RunWith(HazelcastParallelClassRunner.class)
@Category({QuickTest.class, ParallelJVMTest.class})
public class ReflectiveClassFilterTest {

    private final ReflectiveClassFilter filter = new ReflectiveClassFilter(new CompactSerializationConfig(),
            ExtraReflectiveCompactSerializationRestrictions.NO_RESTRICTIONS);

    @Test
    public void testIsNotRestricted_whenClassIsInDefaultPackage() throws IOException {
        Class<?> defaultPackageClass = defineClassInDefaultPackage("DefaultPackageDto");
        assertEquals("DefaultPackageDto", defaultPackageClass.getName());

        assertFalse(filter.isRestricted(defaultPackageClass));
    }

    @Test
    public void testIsRestricted_whenClassIsPrimitiveOrArray() {
        assertTrue(filter.isRestricted(int.class));
        assertTrue(filter.isRestricted(void.class));
        assertTrue(filter.isRestricted(int[].class));
        assertTrue(filter.isRestricted(ReflectiveClassFilterTest[].class));
    }

    // Checkstyle does not allow source files in the default package, so an empty class file is written here.
    private static Class<?> defineClassInDefaultPackage(String name) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeInt(0xCAFEBABE);
            out.writeShort(0);
            out.writeShort(50);
            out.writeShort(5);
            out.writeByte(1);
            out.writeUTF(name);
            out.writeByte(7);
            out.writeShort(1);
            out.writeByte(1);
            out.writeUTF("java/lang/Object");
            out.writeByte(7);
            out.writeShort(3);
            out.writeShort(0x0021);
            out.writeShort(2);
            out.writeShort(4);
            out.writeShort(0);
            out.writeShort(0);
            out.writeShort(0);
            out.writeShort(0);
        }
        byte[] code = bytes.toByteArray();
        return new ClassLoader(ReflectiveClassFilterTest.class.getClassLoader()) {
            Class<?> define() {
                return defineClass(name, code, 0, code.length);
            }
        }.define();
    }
}
