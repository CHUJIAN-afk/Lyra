package first.lyra;

import first.lyra.mixin.LyraMixinPlugin;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 通过 ASM 静态扫描编译产物，校验 1.20.1 Forge 专用服务端客户端类隔离、可选依赖和事件注解规范。 */
class DedicatedServerSafetyTest {

    private static final String ONLY_IN_DESC = "Lnet/minecraftforge/api/distmarker/OnlyIn;";
    private static final String SUBSCRIBE_EVENT_DESC = "Lnet/minecraftforge/eventbus/api/SubscribeEvent;";
    private static final String EVENT_BUS_SUBSCRIBER_DESC = "Lnet/minecraftforge/fml/common/Mod$EventBusSubscriber;";
    private static final List<String> FORBIDDEN_CLIENT_PREFIXES = List.of(
            "net/minecraft/client/",
            "net/minecraftforge/client/",
            "com/mojang/blaze3d/",
            "net/irisshaders/",
            "first/lyra/client/"
    );

    private static Map<String, ClassNode> classes;
    private static Set<String> clientOnlyClasses;

    @BeforeAll
    static void loadCompiledClasses() throws IOException {
        Path classesDir = Path.of(System.getProperty("lyra.mainClassesDir", "build/classes/java/main"));
        assertTrue(Files.isDirectory(classesDir), "Main classes directory not found: " + classesDir);
        classes = new HashMap<>();
        try (Stream<Path> walk = Files.walk(classesDir)) {
            List<Path> files = walk.filter(path -> path.toString().endsWith(".class")).toList();
            for (Path file : files) {
                ClassNode node = new ClassNode();
                try (InputStream in = Files.newInputStream(file)) {
                    new ClassReader(in).accept(node, 0);
                }
                classes.put(node.name, node);
            }
        }
        assertFalse(classes.isEmpty(), "Expected compiled classes in " + classesDir);

        clientOnlyClasses = new HashSet<>();
        for (ClassNode node : classes.values()) {
            if (isClientOnlyClass(node)) {
                clientOnlyClasses.add(node.name);
            }
        }
    }

    @Test
    void allTopLevelClientClassesHaveOnlyInClient() {
        List<String> missing = new ArrayList<>();
        for (ClassNode node : classes.values()) {
            if (node.name.startsWith("first/lyra/client/") && !node.name.contains("$")) {
                if (!hasOnlyInClient(node.visibleAnnotations, node.invisibleAnnotations)) {
                    missing.add(node.name);
                }
            }
        }
        assertTrue(missing.isEmpty(), "Client classes missing @OnlyIn(Dist.CLIENT): " + missing);
    }

    @Test
    void allClientMixinsHaveOnlyInClient() throws IOException {
        Path mixinConfig = Path.of("src/main/resources/lyra.mixins.json");
        String json = Files.readString(mixinConfig, StandardCharsets.UTF_8);
        int clientIndex = json.indexOf("\"client\"");
        assertTrue(clientIndex >= 0, "Expected client section in lyra.mixins.json");
        int start = json.indexOf('[', clientIndex);
        int end = json.indexOf(']', start);
        String body = json.substring(start + 1, end);

        List<String> missing = new ArrayList<>();
        for (String line : body.split(",")) {
            String name = line.trim().replace("\"", "");
            if (!name.isEmpty()) {
                String internalName = "first/lyra/mixin/" + name.replace('.', '/');
                ClassNode node = classes.get(internalName);
                assertTrue(node != null, "Missing compiled client mixin: " + internalName);
                if (!hasOnlyInClient(node.visibleAnnotations, node.invisibleAnnotations)) {
                    missing.add(internalName);
                }
            }
        }
        assertTrue(missing.isEmpty(), "Client mixins missing @OnlyIn(Dist.CLIENT): " + missing);
    }

    @Test
    void clientEventSubscribersRestrictToClientDist() {
        List<String> violations = new ArrayList<>();
        for (ClassNode node : classes.values()) {
            if (node.name.startsWith("first/lyra/client/")) {
                AnnotationNode subscriber = findAnnotation(node.visibleAnnotations, EVENT_BUS_SUBSCRIBER_DESC);
                if (subscriber != null && !hasClientDistValue(subscriber)) {
                    violations.add(node.name);
                }
            }
        }
        assertTrue(violations.isEmpty(), "Client @EventBusSubscriber missing Dist.CLIENT: " + violations);
    }

    @Test
    void allSubscribeEventMethodsArePublic() {
        List<String> nonPublic = new ArrayList<>();
        for (ClassNode node : classes.values()) {
            for (MethodNode method : node.methods) {
                if (findAnnotation(method.visibleAnnotations, SUBSCRIBE_EVENT_DESC) != null) {
                    if ((method.access & Opcodes.ACC_PUBLIC) == 0) {
                        nonPublic.add(node.name + "#" + method.name + method.desc);
                    }
                }
            }
        }
        assertTrue(nonPublic.isEmpty(), "Forge 1.20.1 requires @SubscribeEvent methods to be public: " + nonPublic);
    }

    @Test
    void commonClassesDoNotLeakClientClasses() {
        List<String> leaks = new ArrayList<>();
        for (ClassNode node : classes.values()) {
            if (clientOnlyClasses.contains(node.name)) {
                continue;
            }
            checkTypeRef(node.name + " extends", node.superName, leaks);
            for (String iface : node.interfaces) {
                checkTypeRef(node.name + " implements", iface, leaks);
            }
            for (FieldNode field : node.fields) {
                if (!hasOnlyInClient(field.visibleAnnotations, field.invisibleAnnotations)) {
                    checkDescriptor(node.name + "." + field.name, field.desc, leaks);
                }
            }
            Set<String> distGuardedLambdas = collectDistExecutorTargets(node);
            for (MethodNode method : node.methods) {
                if (hasOnlyInClient(method.visibleAnnotations, method.invisibleAnnotations)) {
                    continue;
                }
                if (distGuardedLambdas.contains(method.name + method.desc)) {
                    // DistExecutor 内部 lambda 只允许指向受 @OnlyIn(Dist.CLIENT) 隔离的桥接类，不允许直接触碰 MC/Forge 客户端类。
                    checkMethodBodyOnlyDirectClientLeaks(node.name, method, leaks);
                    continue;
                }
                checkDescriptor(node.name + "#" + method.name + method.desc, method.desc, leaks);
                checkMethodBody(node.name, method, distGuardedLambdas, leaks);
            }
        }
        assertTrue(leaks.isEmpty(), "Dedicated-server client class leaks detected:\n" + String.join("\n", leaks));
    }

    @Test
    void optionalDependenciesAreStrictlyIsolated() throws IOException {
        List<String> violations = new ArrayList<>();
        for (ClassNode node : classes.values()) {
            boolean allowGecko = node.name.startsWith("first/lyra/mixin/gecko/") || node.name.startsWith("first/lyra/client/render/geo/");
            boolean allowIris = node.name.startsWith("first/lyra/mixin/iris/") || node.name.equals("first/lyra/client/render/IrisCompat");
            Set<String> refs = collectAllReferencedOwners(node);
            for (String ref : refs) {
                if (ref.startsWith("software/bernie/geckolib/") && !allowGecko) {
                    violations.add(node.name + " unexpectedly references GeckoLib: " + ref);
                }
                if (ref.startsWith("net/irisshaders/") && !allowIris) {
                    violations.add(node.name + " unexpectedly references Iris/Oculus: " + ref);
                }
                if (ref.startsWith("net/neoforged/")) {
                    violations.add(node.name + " references NeoForge: " + ref);
                }
                if (ref.toLowerCase().contains("portlib")) {
                    violations.add(node.name + " references PortLib: " + ref);
                }
            }
        }
        assertTrue(violations.isEmpty(), "Optional/forbidden dependency violations:\n" + String.join("\n", violations));

        String modsToml = Files.readString(Path.of("src/main/templates/META-INF/mods.toml"), StandardCharsets.UTF_8);
        assertFalse(modsToml.toLowerCase().contains("portlib"), "mods.toml must not reference PortLib");
        int geckoIdx = modsToml.indexOf("modId = \"geckolib\"");
        assertTrue(geckoIdx >= 0, "mods.toml should declare optional geckolib dependency");
        String geckoBlock = modsToml.substring(geckoIdx, Math.min(modsToml.length(), geckoIdx + 120));
        assertTrue(geckoBlock.contains("mandatory = false"), "geckolib dependency must be optional");

        LyraMixinPlugin plugin = new LyraMixinPlugin();
        assertTrue(plugin.shouldApplyMixin("net.minecraft.world.entity.LivingEntity", "first.lyra.mixin.LivingEntityMixin"));
        assertFalse(plugin.shouldApplyMixin("first.lyra.common.attachmentEntity.AttachmentEntity", "first.lyra.mixin.gecko.AttachmentEntityMixin"),
                "GeckoLib mixin must not apply when GeckoLib is absent on runtime classpath");
        assertFalse(plugin.shouldApplyMixin("net.irisshaders.iris.shadows.ShadowRenderer", "first.lyra.mixin.iris.IrisShadowRendererMixin"),
                "Oculus/Iris mixin must not apply when Oculus/Iris is absent on runtime classpath");
    }

    private static boolean isClientOnlyClass(ClassNode node) {
        if (hasOnlyInClient(node.visibleAnnotations, node.invisibleAnnotations)) {
            return true;
        }
        int dollar = node.name.indexOf('$');
        while (dollar > 0) {
            String outerName = node.name.substring(0, dollar);
            ClassNode outer = classes.get(outerName);
            if (outer != null && hasOnlyInClient(outer.visibleAnnotations, outer.invisibleAnnotations)) {
                return true;
            }
            dollar = node.name.indexOf('$', dollar + 1);
        }
        return false;
    }

    private static boolean hasOnlyInClient(List<AnnotationNode> visible, List<AnnotationNode> invisible) {
        List<AnnotationNode> all = new ArrayList<>();
        if (visible != null) {
            all.addAll(visible);
        }
        if (invisible != null) {
            all.addAll(invisible);
        }
        AnnotationNode ann = findAnnotation(all, ONLY_IN_DESC);
        if (ann != null && ann.values != null) {
            for (int i = 0; i < ann.values.size() - 1; i += 2) {
                if ("value".equals(ann.values.get(i)) && ann.values.get(i + 1) instanceof String[] enumVal && "CLIENT".equals(enumVal[1])) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean hasClientDistValue(AnnotationNode ann) {
        if (ann.values == null) {
            return false;
        }
        for (int i = 0; i < ann.values.size() - 1; i += 2) {
            if ("value".equals(ann.values.get(i)) && ann.values.get(i + 1) instanceof List<?> list) {
                if (list.size() == 1 && list.get(0) instanceof String[] enumVal && "CLIENT".equals(enumVal[1])) {
                    return true;
                }
            }
        }
        return false;
    }

    private static AnnotationNode findAnnotation(List<AnnotationNode> annotations, String desc) {
        if (annotations != null) {
            for (AnnotationNode ann : annotations) {
                if (desc.equals(ann.desc)) {
                    return ann;
                }
            }
        }
        return null;
    }

    private static Set<String> collectDistExecutorTargets(ClassNode node) {
        Set<String> guarded = new HashSet<>();
        for (MethodNode method : node.methods) {
            AbstractInsnNode[] insns = method.instructions.toArray();
            for (int i = 0; i < insns.length; i++) {
                if (insns[i] instanceof MethodInsnNode call
                        && call.owner.equals("net/minecraftforge/fml/DistExecutor")
                        && (call.name.equals("unsafeRunWhenOn") || call.name.equals("unsafeCallWhenOn"))) {
                    for (int j = i - 1; j >= Math.max(0, i - 6); j--) {
                        if (insns[j] instanceof InvokeDynamicInsnNode indy) {
                            collectLambdaHandles(node, indy, guarded);
                            break;
                        }
                    }
                }
            }
        }
        return guarded;
    }

    private static void collectLambdaHandles(ClassNode node, InvokeDynamicInsnNode indy, Set<String> guarded) {
        for (Object arg : indy.bsmArgs) {
            if (arg instanceof Handle handle && handle.getOwner().equals(node.name)) {
                String key = handle.getName() + handle.getDesc();
                if (guarded.add(key)) {
                    for (MethodNode m : node.methods) {
                        if ((m.name + m.desc).equals(key)) {
                            for (AbstractInsnNode insn : m.instructions) {
                                if (insn instanceof InvokeDynamicInsnNode nested) {
                                    collectLambdaHandles(node, nested, guarded);
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private static void checkMethodBody(String className, MethodNode method, Set<String> guardedLambdas, List<String> leaks) {
        String loc = className + "#" + method.name + method.desc;
        for (AbstractInsnNode insn : method.instructions) {
            if (insn instanceof MethodInsnNode m) {
                checkTypeRef(loc + " calls " + m.owner + "#" + m.name, m.owner, leaks);
                checkDescriptor(loc + " call desc " + m.owner + "#" + m.name, m.desc, leaks);
            } else if (insn instanceof FieldInsnNode f) {
                checkTypeRef(loc + " accesses " + f.owner + "." + f.name, f.owner, leaks);
                checkDescriptor(loc + " field desc " + f.owner + "." + f.name, f.desc, leaks);
            } else if (insn instanceof TypeInsnNode t) {
                checkTypeRef(loc + " type", t.desc, leaks);
            } else if (insn instanceof LdcInsnNode ldc && ldc.cst instanceof Type type) {
                checkType(loc + " ldc", type, leaks);
            } else if (insn instanceof InvokeDynamicInsnNode indy) {
                for (Object arg : indy.bsmArgs) {
                    if (arg instanceof Handle h && !(h.getOwner().equals(className) && guardedLambdas.contains(h.getName() + h.getDesc()))) {
                        checkTypeRef(loc + " lambda handle " + h.getOwner() + "#" + h.getName(), h.getOwner(), leaks);
                        checkDescriptor(loc + " lambda desc", h.getDesc(), leaks);
                    }
                }
            }
        }
    }

    private static void checkMethodBodyOnlyDirectClientLeaks(String className, MethodNode method, List<String> leaks) {
        String loc = className + "#" + method.name + " (DistExecutor lambda)";
        for (AbstractInsnNode insn : method.instructions) {
            if (insn instanceof MethodInsnNode m && isDirectMinecraftClientType(m.owner)) {
                leaks.add(loc + " directly calls Minecraft/Forge client class: " + m.owner + "#" + m.name);
            } else if (insn instanceof FieldInsnNode f && isDirectMinecraftClientType(f.owner)) {
                leaks.add(loc + " directly accesses Minecraft/Forge client class: " + f.owner + "." + f.name);
            }
        }
    }

    private static boolean isDirectMinecraftClientType(String internalName) {
        return internalName.startsWith("net/minecraft/client/")
                || internalName.startsWith("net/minecraftforge/client/")
                || internalName.startsWith("com/mojang/blaze3d/")
                || internalName.startsWith("net/irisshaders/");
    }

    private static void checkDescriptor(String location, String desc, List<String> leaks) {
        Type type = Type.getType(desc);
        if (type.getSort() == Type.METHOD) {
            checkType(location, type.getReturnType(), leaks);
            for (Type arg : type.getArgumentTypes()) {
                checkType(location, arg, leaks);
            }
        } else {
            checkType(location, type, leaks);
        }
    }

    private static void checkType(String location, Type type, List<String> leaks) {
        if (type.getSort() == Type.ARRAY) {
            checkType(location, type.getElementType(), leaks);
        } else if (type.getSort() == Type.OBJECT) {
            checkTypeRef(location, type.getInternalName(), leaks);
        }
    }

    private static void checkTypeRef(String location, String internalName, List<String> leaks) {
        if (internalName == null) {
            return;
        }
        String normalized = internalName.startsWith("[") ? Type.getType(internalName).getElementType().getInternalName() : internalName;
        if (clientOnlyClasses.contains(normalized)) {
            leaks.add(location + " -> @OnlyIn(CLIENT) " + normalized);
            return;
        }
        for (String prefix : FORBIDDEN_CLIENT_PREFIXES) {
            if (normalized.startsWith(prefix)) {
                leaks.add(location + " -> " + normalized);
                return;
            }
        }
    }

    private static Set<String> collectAllReferencedOwners(ClassNode node) {
        Set<String> refs = new HashSet<>();
        if (node.superName != null) {
            refs.add(node.superName);
        }
        refs.addAll(node.interfaces);
        for (FieldNode f : node.fields) {
            collectFromType(Type.getType(f.desc), refs);
        }
        for (MethodNode m : node.methods) {
            collectFromType(Type.getType(m.desc), refs);
            for (AbstractInsnNode insn : m.instructions) {
                if (insn instanceof MethodInsnNode call) {
                    refs.add(call.owner);
                    collectFromType(Type.getType(call.desc), refs);
                } else if (insn instanceof FieldInsnNode field) {
                    refs.add(field.owner);
                    collectFromType(Type.getType(field.desc), refs);
                } else if (insn instanceof TypeInsnNode typeInsn) {
                    refs.add(typeInsn.desc);
                } else if (insn instanceof LdcInsnNode ldc && ldc.cst instanceof Type t) {
                    collectFromType(t, refs);
                }
            }
        }
        return refs;
    }

    private static void collectFromType(Type type, Set<String> refs) {
        if (type.getSort() == Type.METHOD) {
            collectFromType(type.getReturnType(), refs);
            for (Type arg : type.getArgumentTypes()) {
                collectFromType(arg, refs);
            }
        } else if (type.getSort() == Type.ARRAY) {
            collectFromType(type.getElementType(), refs);
        } else if (type.getSort() == Type.OBJECT) {
            refs.add(type.getInternalName());
        }
    }
}
