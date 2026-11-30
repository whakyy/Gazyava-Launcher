package com.mio.libpatcher.transformer;

import com.mio.libpatcher.util.LogUtil;

import javassist.CtClass;
import javassist.bytecode.CodeIterator;
import javassist.bytecode.ConstPool;
import javassist.bytecode.MethodInfo;
import javassist.bytecode.Opcode;

/** Minecraft 26.3: SDL and LWJGL return different glGetError addresses with Android renderers. */
public class RenderPearlTransformer implements BaseTransformer {
    @Override
    public String getTargetClassName() {
        return "com.mojang.renderpearl.backend.opengl.GlBackend";
    }

    @Override
    public void transform(CtClass clazz) throws Throwable {
        MethodInfo method = clazz.getDeclaredMethod("loadLibrary").getMethodInfo();
        ConstPool cp = method.getConstPool();
        CodeIterator it = method.getCodeAttribute().iterator();
        int patched = 0;
        while (it.hasNext()) {
            int pos = it.next();
            if (it.byteAt(pos) != Opcode.INVOKESTATIC) continue;
            if (!"SDL_GL_GetProcAddress".equals(cp.getMethodrefName(it.u16bitAt(pos + 1)))) continue;
            // Stack: [long lwjglAddress, String]. Compare the LWJGL address with itself.
            it.writeByte(Opcode.POP, pos);
            it.writeByte(Opcode.DUP2, pos + 1);
            it.writeByte(Opcode.NOP, pos + 2);
            patched++;
        }
        if (patched != 1) throw new IllegalStateException("glGetError check not found: " + patched);
        LogUtil.info("Gazyava: glGetError check patched");
    }
}
