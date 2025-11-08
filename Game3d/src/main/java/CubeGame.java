import org.joml.*;
import org.lwjgl.*;
import org.lwjgl.glfw.*;
import org.lwjgl.opengl.*;
import org.lwjgl.system.*;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import java.nio.IntBuffer;
import java.lang.Math;

import java.util.List;
import java.util.ArrayList;

import static org.lwjgl.glfw.Callbacks.*;
import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.opengl.GL11.*;
import static org.lwjgl.opengl.GL20.*;
import static org.lwjgl.opengl.GL30.*;
import static org.lwjgl.system.MemoryUtil.*;
import java.nio.FloatBuffer;


public class CubeGame {
    private long window;
    private int width = 1200, height = 800;

    // Cube
    private int cubeVAO, cubeVBO, cubeEBO;
    private final Vector3f cubePos = new Vector3f(0, 0.5f, 0);
    private final Vector3f cubeRot = new Vector3f(0, 0, 0);
    private final Vector3f cubeVelocity = new Vector3f(0, 0, 0);

    // MỚI: Sphere
    private Vector3f spherePos = new Vector3f(0, 0.5f, 0);
    private Vector3f sphereVelocity = new Vector3f();
    private Vector3f sphereRot = new Vector3f();
    private int sphereVAO, sphereVBO, sphereEBO;
    private int sphereIndexCount;

    // Ground
    private int groundVAO, groundVBO, groundEBO;

    // Camera
    private final Vector3f cameraPos = new Vector3f(0, 3, 5);
    private final Vector3f cameraTarget = new Vector3f();
    private float cameraYaw = -90, cameraPitch = -20;
    private boolean firstMouse = true;
    private float lastX = width / 2f, lastY = height / 2f;

    // Shader
    private int shaderProgram;

    // Timing
    private float deltaTime = 0, lastFrame = 0;

    // Input
    private final boolean[] keys = new boolean[1024];

    //Shoot// Danh sách đạn
    private final List<Bullet> bullets = new ArrayList<>();
    private float lastShootTime = 0;
    private static final float SHOOT_COOLDOWN = 0.3f; // 3 viên/giây


    private float fpsTime = 0;
    private int fpsCount = 0;

    // === PLAYER HP ===
    private float playerHP = 100.0f;
    private static final float MAX_HP = 100.0f;
    private boolean isDead = false;
    private float respawnTimer = 5f;

    // === ENEMY ATTACK ===
    private static final float ENEMY_SPEED = 3.0f;
    private static final float ENEMY_DAMAGE = 10.0f;
    private static final float ATTACK_COOLDOWN = 1.0f;

    // === UI (HP BAR) ===
    private int uiShaderProgram;
    private int uiVAO, uiVBO;
    private float flashTimer = 0.0f;
    private static final float FLASH_INTERVAL = 0.33f; // 1.5 lần/giây
    private boolean isFlashing = false;


    // === ĐỘ KHÓ ĐỘNG ===
    private static final float BASE_ENEMY_SPEED = 3.0f;
    private static final float BASE_ENEMY_DAMAGE = 10.0f;
    private static final float BASE_ATTACK_COOLDOWN = 1.0f;
    private static final float BASE_SPAWN_INTERVAL = 2.0f;

    private static final float MAX_DIFFICULTY_MULTIPLIER = 3.0f; // Tối đa x3


    // Enemy
    private final List<Enemy> enemies = new ArrayList<>();
    private int score = 0;
    private float lastSpawnTime = 0;
    private static final float SPAWN_INTERVAL = 2.0f;



    // === UI ENEMIES KILLED ===
    private int enemiesKilled = 0;
    private int textVAO, textVBO;
    private int digitTexture; // Texture 0-9
    private static final int MAX_DIGITS = 4; // Hiển thị 0000

    // === TEXT UI (NO PNG) ===
    private int lineVAO, lineVBO;


    private  class Enemy {
        Vector3f pos = new Vector3f();
        Vector3f vel = new Vector3f();
        float life = 1.0f;
        float size = 0.8f;
        float lastAttackTime = 0;

        Enemy() {
            respawn();
        }

        void respawn() {
            pos.set(
                    (float)(java.lang.Math.random() - 0.5f) * 40,
                    0.5f,
                    (float)(java.lang.Math.random() - 0.5f) * 40
            );
            vel.set(0, 0, 0);
        }

        void update(float delta, Vector3f playerPos, float currentTime) {
            if (life <= 0) return;

            // AI: đuổi theo người chơi
            Vector3f dir = new Vector3f(playerPos).sub(pos).normalize();
            dir.y = 0; // chỉ chạy trên mặt đất
            vel.set(dir).mul(ENEMY_SPEED);

            // Di chuyển
            pos.add(vel.x * delta, 0, vel.z * delta);

            // Giữ trong map
            if (java.lang.Math.abs(pos.x) > 45) pos.x = 45 * Math.signum(pos.x);
            if (java.lang.Math.abs(pos.z) > 45) pos.z = 45 * Math.signum(pos.z);

            // Tấn công khi gần
            float dist = pos.distance(playerPos);
            if (dist < 1.5f && currentTime - lastAttackTime > ATTACK_COOLDOWN) {
                // Gây sát thương
                playerHP -= ENEMY_DAMAGE;
                lastAttackTime = currentTime;
                System.out.println("KẺ THÙ TẤN CÔNG! HP còn: " + playerHP);
            }

        }

        boolean isHit(Vector3f bulletPos) {
            return pos.distance(bulletPos) < size + 0.2f;
        }
    }
    private boolean lastKeyStateF = false;


    // UI
    private int fpsCounter = 0;
    protected String fpsString = "FPS: 0";

    // Cube vertices (position + normal)
    private static final float[] cubeVertices = {
            // Back face
            -0.5f, -0.5f, -0.5f,  0.0f,  0.0f, -1.0f,
            0.5f, -0.5f, -0.5f,  0.0f,  0.0f, -1.0f,
            0.5f,  0.5f, -0.5f,  0.0f,  0.0f, -1.0f,
            -0.5f,  0.5f, -0.5f,  0.0f,  0.0f, -1.0f,
            // Front face
            -0.5f, -0.5f,  0.5f,  0.0f,  0.0f,  1.0f,
            0.5f, -0.5f,  0.5f,  0.0f,  0.0f,  1.0f,
            0.5f,  0.5f,  0.5f,  0.0f,  0.0f,  1.0f,
            -0.5f,  0.5f,  0.5f,  0.0f,  0.0f,  1.0f,
            // Left face
            -0.5f, -0.5f, -0.5f, -1.0f,  0.0f,  0.0f,
            -0.5f, -0.5f,  0.5f, -1.0f,  0.0f,  0.0f,
            -0.5f,  0.5f,  0.5f, -1.0f,  0.0f,  0.0f,
            -0.5f,  0.5f, -0.5f, -1.0f,  0.0f,  0.0f,
            // Right face
            0.5f, -0.5f, -0.5f,  1.0f,  0.0f,  0.0f,
            0.5f, -0.5f,  0.5f,  1.0f,  0.0f,  0.0f,
            0.5f,  0.5f,  0.5f,  1.0f,  0.0f,  0.0f,
            0.5f,  0.5f, -0.5f,  1.0f,  0.0f,  0.0f,
            // Bottom face
            -0.5f, -0.5f, -0.5f,  0.0f, -1.0f,  0.0f,
            0.5f, -0.5f, -0.5f,  0.0f, -1.0f,  0.0f,
            0.5f, -0.5f,  0.5f,  0.0f, -1.0f,  0.0f,
            -0.5f, -0.5f,  0.5f,  0.0f, -1.0f,  0.0f,
            // Top face
            -0.5f,  0.5f, -0.5f,  0.0f,  1.0f,  0.0f,
            0.5f,  0.5f, -0.5f,  0.0f,  1.0f,  0.0f,
            0.5f,  0.5f,  0.5f,  0.0f,  1.0f,  0.0f,
            -0.5f,  0.5f,  0.5f,  0.0f,  1.0f,  0.0f
    };

    private static final int[] cubeIndices = {
            0,1,2, 2,3,0, 4,5,6, 6,7,4,
            8,9,10,10,11,8, 12,13,14,14,15,12,
            16,17,18,18,19,16, 20,21,22,22,23,20
    };

    private static final float[] groundVertices = {
            -50f, 0f, -50f,  0f, 1f, 0f,
            50f, 0f, -50f,  0f, 1f, 0f,
            50f, 0f,  50f,  0f, 1f, 0f,
            -50f, 0f,  50f,  0f, 1f, 0f
    };
    private static final int[] groundIndices = {0,1,2, 2,3,0};

    public void run() {
        init();
        setupCube();
        setupGround();
        shaderProgram = createShaderProgram();

        while (!glfwWindowShouldClose(window)) {
            float currentFrame = (float) glfwGetTime();
            deltaTime = currentFrame - lastFrame;
            lastFrame = currentFrame;

            processInput();
            update();
            render();
            updateFPS();


            glfwSwapBuffers(window);
            glfwPollEvents();
        }

        cleanup();
    }

    private int createUIShaderProgram() {
        String vert = loadShader("shaders/ui_vertex.glsl");
        String frag = loadShader("shaders/ui_fragment.glsl");
        int v = compileShader(GL_VERTEX_SHADER, vert);
        int f = compileShader(GL_FRAGMENT_SHADER, frag);
        int prog = glCreateProgram();
        glAttachShader(prog, v);
        glAttachShader(prog, f);
        glLinkProgram(prog);
        glDeleteShader(v);
        glDeleteShader(f);
        return prog;
    }


    private float getDifficultyMultiplier() {
        int enemyCount = enemies.size();
        // Càng nhiều địch → càng khó (tối đa x3)
        float multiplier = 1.0f + (enemyCount / 5.0f); // +0.2 mỗi 5 địch
        return Math.min(multiplier, MAX_DIFFICULTY_MULTIPLIER);
    }

    private void init() {
        GLFWErrorCallback.createPrint(System.err).set();
        if (!glfwInit()) throw new IllegalStateException("GLFW Init failed");

        glfwWindowHint(GLFW_CONTEXT_VERSION_MAJOR, 3);
        glfwWindowHint(GLFW_CONTEXT_VERSION_MINOR, 3);
        glfwWindowHint(GLFW_OPENGL_PROFILE, GLFW_OPENGL_CORE_PROFILE);

        window = glfwCreateWindow(width, height, "3D Rolling Cube - WASD + MOUSE + SPACE", NULL, NULL);
        if (window == NULL) throw new RuntimeException("Failed to create window");

        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer pWidth = stack.mallocInt(1);
            IntBuffer pHeight = stack.mallocInt(1);
            glfwGetWindowSize(window, pWidth, pHeight);
            GLFWVidMode vidmode = glfwGetVideoMode(glfwGetPrimaryMonitor());
            glfwSetWindowPos(window,
                    (vidmode.width() - pWidth.get(0)) / 2,
                    (vidmode.height() - pHeight.get(0)) / 2);
        }

        glfwMakeContextCurrent(window);
        glfwSwapInterval(1);
        glfwShowWindow(window);

        glfwSetInputMode(window, GLFW_CURSOR, GLFW_CURSOR_DISABLED);
        glfwSetCursorPosCallback(window, this::mouseCallback);
        glfwSetKeyCallback(window, (w, k, s, a, m) -> {
            if (a == GLFW_PRESS) keys[k] = true;
            if (a == GLFW_RELEASE) keys[k] = false;
            if (k == GLFW_KEY_ESCAPE && a == GLFW_PRESS) glfwSetWindowShouldClose(w, true);
        });

        GL.createCapabilities();
        glEnable(GL_DEPTH_TEST);
        glClearColor(0.5f, 0.7f, 1.0f, 1.0f);


        // Tạo UI
        uiVAO = glGenVertexArrays();
        uiVBO = glGenBuffers();
        glBindVertexArray(uiVAO);
        glBindBuffer(GL_ARRAY_BUFFER, uiVBO);
        glVertexAttribPointer(0, 2, GL_FLOAT, false, 0, 0);
        glEnableVertexAttribArray(0);
        glBindVertexArray(0);

        uiShaderProgram = createUIShaderProgram();
        // Thêm vào cuối init()
        createSphere(0.5f, 36, 18); // bán kính 0.5, 36 kinh độ, 18 vĩ độ


        // Cuối init()
        lineVAO = glGenVertexArrays();
        lineVBO = glGenBuffers();
        glBindVertexArray(lineVAO);
        glBindBuffer(GL_ARRAY_BUFFER, lineVBO);
        glVertexAttribPointer(0, 2, GL_FLOAT, false, 0, 0);
        glEnableVertexAttribArray(0);
        glBindVertexArray(0);
    }

    private void createSphere(float radius, int sectorCount, int stackCount) {
        List<Float> vertices = new ArrayList<>();
        List<Integer> indices = new ArrayList<>();

        float x, y, z, xy;
        float nx, ny, nz, lengthInv = 1.0f / radius;
        float s, t;

        float sectorStep = 2 * (float) java.lang.Math.PI / sectorCount;
        float stackStep = (float) java.lang.Math.PI / stackCount;
        float sectorAngle, stackAngle;

        for (int i = 0; i <= stackCount; ++i) {
            stackAngle = (float) java.lang.Math.PI / 2 - i * stackStep;
            xy = radius * (float) java.lang.Math.cos(stackAngle);
            z = radius * (float) java.lang.Math.sin(stackAngle);

            for (int j = 0; j <= sectorCount; ++j) {
                sectorAngle = j * sectorStep;

                x = xy * (float) java.lang.Math.cos(sectorAngle);
                y = xy * (float) java.lang.Math.sin(sectorAngle);

                nx = x * lengthInv;
                ny = y * lengthInv;
                nz = z * lengthInv;

                s = (float) j / sectorCount;
                t = (float) i / stackCount;

                // Vị trí + Normal (không cần texture)
                vertices.add(x); vertices.add(y); vertices.add(z);
                vertices.add(nx); vertices.add(ny); vertices.add(nz);
            }
        }

        int k1, k2;
        for (int i = 0; i < stackCount; ++i) {
            k1 = i * (sectorCount + 1);
            k2 = k1 + sectorCount + 1;

            for (int j = 0; j < sectorCount; ++j, ++k1, ++k2) {
                if (i != 0) {
                    indices.add(k1);
                    indices.add(k2);
                    indices.add(k1 + 1);
                }

                if (i != (stackCount - 1)) {
                    indices.add(k1 + 1);
                    indices.add(k2);
                    indices.add(k2 + 1);
                }
            }
        }

        // Tạo VAO/VBO/EBO
        sphereVAO = glGenVertexArrays();
        sphereVBO = glGenBuffers();
        sphereEBO = glGenBuffers();

        glBindVertexArray(sphereVAO);

        FloatBuffer vertBuf = BufferUtils.createFloatBuffer(vertices.size());
        // ĐÚNG (float[])
        float[] vertexArray = new float[vertices.size()];
        for (int i = 0; i < vertices.size(); i++) {
            vertexArray[i] = vertices.get(i);
        }
        vertBuf.put(vertexArray).flip();
        glBindBuffer(GL_ARRAY_BUFFER, sphereVBO);
        glBufferData(GL_ARRAY_BUFFER, vertBuf, GL_STATIC_DRAW);

        IntBuffer indBuf = BufferUtils.createIntBuffer(indices.size());
        indBuf.put(indices.stream().mapToInt(Integer::intValue).toArray()).flip();
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, sphereEBO);
        glBufferData(GL_ELEMENT_ARRAY_BUFFER, indBuf, GL_STATIC_DRAW);

        // Vị trí (location = 0)
        glVertexAttribPointer(0, 3, GL_FLOAT, false, 6 * 4, 0);
        glEnableVertexAttribArray(0);
        // Normal (location = 1)
        glVertexAttribPointer(1, 3, GL_FLOAT, false, 6 * 4, 3 * 4);
        glEnableVertexAttribArray(1);

        glBindVertexArray(0);

        sphereIndexCount = indices.size();
    }


    private void renderText(String text, float x, float y, float scale) {
        // TỰ ĐỘNG CHUẨN HÓA TỌA ĐỘ: từ [-1,1] → phù hợp 1200x800
        float aspect = (float) width / height; // 1200/800 = 1.5
        float normX = (x * 2.0f) - 1.0f;       // chuyển từ [0,1] → [-1,1]
        float normY = 1.0f - (y * 2.0f);       // đảo Y
        float normScale = scale * 2.0f / height; // scale theo pixel

        glUseProgram(uiShaderProgram);
        glDisable(GL_DEPTH_TEST);
        glBindVertexArray(lineVAO);

        float cursorX = normX;
        for (char c : text.toCharArray()) {
            if (c == ' ') {
                cursorX += normScale * 0.5f * aspect;
                continue;
            }
            float[] lines = getCharLines(c);
            if (lines == null) continue;

            for (int i = 0; i < lines.length; i += 4) {
                float x1 = cursorX + lines[i] * normScale * aspect;
                float y1 = normY + lines[i+1] * normScale;
                float x2 = cursorX + lines[i+2] * normScale * aspect;
                float y2 = normY + lines[i+3] * normScale;

                float[] vertices = {x1, y1, x2, y2};
                FloatBuffer fb = BufferUtils.createFloatBuffer(vertices.length);
                fb.put(vertices).flip();
                glBindBuffer(GL_ARRAY_BUFFER, lineVBO);
                glBufferData(GL_ARRAY_BUFFER, fb, GL_STATIC_DRAW);
                glDrawArrays(GL_LINES, 0, 2);
            }
            cursorX += normScale * 0.8f * aspect;
        }

        glEnable(GL_DEPTH_TEST);
    }

    private float[] getCharLines(char c) {
        return switch (c) {
            case '0' -> new float[] {0,0,1,0, 1,0,1,1, 1,1,0,1, 0,1,0,0};
            case '1' -> new float[] {0.5f,0,0.5f,1};
            case '2' -> new float[] {0,1,1,1, 1,1,1,0.5f, 1,0.5f,0,0.5f, 0,0.5f,0,0, 0,0,1,0};
            case '3' -> new float[] {0,1,1,1, 1,1,1,0, 1,0,0,0, 0.5f,0.5f,0.5f,0.5f};
            case '4' -> new float[] {0,1,0,0.5f, 0,0.5f,1,0.5f, 1,1,1,0};
            case '5' -> new float[] {1,1,0,1, 0,1,0,0.5f, 0,0.5f,1,0.5f, 1,0.5f,1,0, 1,0,0,0};
            case '6' -> new float[] {1,1,0,1, 0,1,0,0, 0,0,1,0, 1,0,1,0.5f, 1,0.5f,0,0.5f};
            case '7' -> new float[] {0,1,1,1, 1,1,0.5f,0};
            case '8' -> new float[] {0,1,1,1, 1,1,1,0, 1,0,0,0, 0,0,0,1, 0.5f,0.5f,0.5f,0.5f};
            case '9' -> new float[] {0,0,1,0, 1,0,1,1, 1,1,0,1, 0,1,0,0.5f, 0,0.5f,1,0.5f};
            case 'E' -> new float[] {1,1,0,1, 0,1,0,0, 0,0,1,0, 0.5f,0.5f,0.5f,0.5f};
            case 'N' -> new float[] {0,0,0,1, 0,1,1,0, 1,0,1,1};
            case 'M' -> new float[] {0,0,0,1, 0,1,0.5f,0.5f, 0.5f,0.5f,1,1, 1,1,1,0};
            case 'I' -> new float[] {0,1,1,1, 0.5f,1,0.5f,0, 0,0,1,0};
            case 'S' -> new float[] {1,1,0,1, 0,1,0,0.5f, 0,0.5f,1,0.5f, 1,0.5f,1,0, 1,0,0,0};
            case 'K' -> new float[] {0,0,0,1, 0,0.5f,1,1, 0,0.5f,1,0};
            case 'L' -> new float[] {0,1,0,0, 0,0,1,0};
            case 'D' -> new float[] {0,0,0,1, 0,1,0.7f,1, 0.7f,1,1,0.5f, 1,0.5f,0.7f,0, 0.7f,0,0,0};
            case ':' -> new float[] {0.4f,0.7f,0.6f,0.7f, 0.4f,0.3f,0.6f,0.3f};
            default -> null;
        };
    }

    private void mouseCallback(long window, double xpos, double ypos) {
        if (firstMouse) {
            lastX = (float) xpos; lastY = (float) ypos; firstMouse = false;
        }
        float xoffset = (float) (xpos - lastX);
        float yoffset = (float) (lastY - ypos);
        lastX = (float) xpos; lastY = (float) ypos;

        float sensitivity = 0.1f;
        cameraYaw += xoffset * sensitivity;
        cameraPitch += yoffset * sensitivity;
        if (cameraPitch > 89.0f) cameraPitch = 89.0f;
        if (cameraPitch < -89.0f) cameraPitch = -89.0f;
    }

    private void updateFPS() {
        fpsCount++;
        fpsTime += deltaTime;
        if (fpsTime >= 1.0f) {
            System.out.println("FPS: " + fpsCount + " | Score: " + score + " | Bullets: " + bullets.size());
            fpsCount = 0;
            fpsTime = 0;
        }
    }

    private static class Bullet {
        Vector3f pos = new Vector3f();
        Vector3f vel = new Vector3f();
        float life = 3.0f; // tồn tại 3 giây

        Bullet(Vector3f start, Vector3f direction) {
            this.pos.set(start);
            this.vel.set(direction).mul(20); // tốc độ 20
        }

        void update(float delta) {
            pos.add(vel.x * delta, vel.y * delta, vel.z * delta);
            vel.y -= 19.6f * delta; // trọng lực
            life -= delta;
        }

        boolean isDead() {
            return life <= 0 || pos.y < 0;
        }
    }

    private void processInput() {
        float speed = 5.0f * deltaTime;
        Vector3f forward = new Vector3f();
        Vector3f right = new Vector3f();

        Vector3f front = new Vector3f(
                (float) java.lang.Math.cos(java.lang.Math.toRadians(cameraYaw)) *
                        (float) java.lang.Math.cos(java.lang.Math.toRadians(cameraPitch)),
                (float) java.lang.Math.sin(java.lang.Math.toRadians(cameraPitch)),
                (float) java.lang.Math.sin(java.lang.Math.toRadians(cameraYaw)) *
                        (float) java.lang.Math.cos(java.lang.Math.toRadians(cameraPitch))
        ).normalize();

        right.set(front).cross(0, 1, 0).normalize();
        forward.set(front).mul(1, 0, 1).normalize();

        if (keys[GLFW_KEY_W]) sphereVelocity.add(forward.mul(speed));
        if (keys[GLFW_KEY_S]) sphereVelocity.sub(forward.mul(speed));
        if (keys[GLFW_KEY_A]) sphereVelocity.sub(right.mul(speed));
        if (keys[GLFW_KEY_D]) sphereVelocity.add(right.mul(speed));
        if (keys[GLFW_KEY_SPACE] && spherePos.y <= 0.5f) sphereVelocity.y = 5.0f;

        // BẮN 1 LẦN KHI NHẤN (SIÊU CHUẨN!)
        if (keys[GLFW_KEY_F] && !lastKeyStateF) {
            shoot();
        }
        lastKeyStateF = keys[GLFW_KEY_F];

        sphereVelocity.mul(0.9f);
        System.out.println("=== DEBUG INPUT ===");
        System.out.println("W: " + keys[GLFW_KEY_W]);
        System.out.println("A: " + keys[GLFW_KEY_A]);
        System.out.println("S: " + keys[GLFW_KEY_S]);
        System.out.println("D: " + keys[GLFW_KEY_D]);
        System.out.println("SPACE: " + keys[GLFW_KEY_SPACE]);
        System.out.println("F (keys): " + keys[GLFW_KEY_F]);
        System.out.println("F (last): " + lastKeyStateF);
        System.out.println("cubePos.y: " + spherePos.y);
        System.out.println("cubeVelocity: " + sphereVelocity);
        System.out.println("====================");
    }

    private void update() {
        float currentTime = (float) glfwGetTime();

        // CUBE PHYSICS
        sphereVelocity.y -= 19.6f * deltaTime;
        spherePos.add(new Vector3f(cubeVelocity).mul(deltaTime));
        if (spherePos.y < 0.5f) {
            spherePos.y = 0.5f;
            spherePos.y = 0;
        }

        float rollSpeed = sphereVelocity.length() * 10;
        sphereRot.x += sphereVelocity.z * rollSpeed;
        sphereRot.z -= sphereVelocity.x * rollSpeed;

        // CAMERA THEO SAU
        Vector3f offset = new Vector3f(0, 3, 7)
                .rotateY((float) java.lang.Math.toRadians(cameraYaw));
        cameraPos.set(spherePos).add(offset);
        cameraTarget.set(spherePos);

        // CẬP NHẬT ĐẠN
        bullets.removeIf(b -> {
            b.update(deltaTime);
            return b.isDead();
        });

        // === CẬP NHẬT KẺ THÙ + TẤN CÔNG + XÓA CHẾT ===
        float difficulty = getDifficultyMultiplier();
        enemies.removeIf(e -> {
// Tốc độ tăng theo độ khó

            if (e.life <= 0) return true;

            // GỌI e.update() ĐỂ CẬP NHẬT AI + VẬN TỐC
            e.update(deltaTime, spherePos, currentTime);


            float currentSpeed = BASE_ENEMY_SPEED * difficulty;
            Vector3f dir = new Vector3f(cubePos).sub(e.pos).normalize();
            dir.y = 0;
            e.vel.set(dir).mul(currentSpeed);
            e.pos.add(e.vel.x * deltaTime, 0, e.vel.z * deltaTime);

            // Giữ trong map
            if (java.lang.Math.abs(e.pos.x) > 45) e.pos.x = 45 * (e.pos.x > 0 ? 1 : -1);
            if (java.lang.Math.abs(e.pos.z) > 45) e.pos.z = 45 * (e.pos.z > 0 ? 1 : -1);

            // Tấn công với cooldown giảm + sát thương tăng
            float currentCooldown = BASE_ATTACK_COOLDOWN / difficulty;
            float currentDamage = BASE_ENEMY_DAMAGE * difficulty;

            float dist = e.pos.distance(spherePos);
            if (dist < 1.5f && currentTime - e.lastAttackTime > currentCooldown) {
                playerHP -= currentDamage;
                e.lastAttackTime = currentTime;
                System.out.printf("KẺ THÙ TẤN CÔNG! HP còn: %.0f (x%.1f độ khó)\n", playerHP, difficulty);
            }
            return false;
        });

        // KIỂM TRA NGƯỜI CHƠI CHẾT
        if (playerHP <= 0 && !isDead) {
            isDead = true;
            respawnTimer = currentTime;
            System.out.println("BẠN ĐÃ CHẾT! Hồi sinh sau 3 giây...");
        }
        if (isDead && currentTime - respawnTimer > 3.0f) {
            resetGame();
            System.out.println("GAME RESET! HP: " + playerHP + " | Score: 0");

        }

        // SPAWN KẺ THÙ (CHỈ KHI SỐNG)
        if (!isDead) {
            float currentSpawnInterval = BASE_SPAWN_INTERVAL / difficulty;
            if (currentTime - lastSpawnTime > currentSpawnInterval) {
                enemies.add(new Enemy());
                lastSpawnTime = currentTime;
            }
        }

        // SPAWN KẺ THÙ
        if (!isDead && currentTime - lastSpawnTime > SPAWN_INTERVAL) {
            enemies.add(new Enemy());
            lastSpawnTime = currentTime;
        }

        // ĐẠN TRÚNG KẺ THÙ
        bullets.removeIf(b -> {
            b.update(deltaTime);
            if (b.isDead()) return true;
            for (Enemy e : enemies) {
                if (e.isHit(b.pos)) {
                    e.life = 0;
                    score += 10;
                    enemiesKilled++;
                    return true;
                }
            }
            return false;
        });

        // FPS
        fpsCounter++;
        fpsTime += deltaTime;
        if (fpsTime > 1.0f) {
            fpsString = String.format(":  " + fpsCounter, score);
            fpsCounter = 0;
            fpsTime = 0;
        }

        // FLASH HP
        flashTimer += deltaTime;
        if (flashTimer >= FLASH_INTERVAL) {
            flashTimer = 0;
            isFlashing = !isFlashing;
        }
    }

    private void resetGame() {
        // Reset người chơi
        playerHP = MAX_HP;
        cubePos.set(0, 0.5f, 0);
        cubeVelocity.set(0, 0, 0);
        cubeRot.set(0, 0, 0);
        isDead = false;

        // Xóa hết đạn
        bullets.clear();

        // Xóa hết kẻ thù
        enemies.clear();

        // Reset score
        score = 0;

        // Reset timer spawn
        lastSpawnTime = (float) glfwGetTime();

        System.out.println("GAME RESET HOÀN TOÀN!");
    }

    private void renderQuad(float[] vertices,boolean isHPBar) {
        glBindVertexArray(uiVAO);
        FloatBuffer fb = BufferUtils.createFloatBuffer(vertices.length);
        fb.put(vertices).flip();
        glBindBuffer(GL_ARRAY_BUFFER, uiVBO);
        glBufferData(GL_ARRAY_BUFFER, fb, GL_STATIC_DRAW);
        if (isHPBar && playerHP <= 30) {
            if (isFlashing) {
                glUniform3f(glGetUniformLocation(uiShaderProgram, "textColor"), 1.0f, 0.0f, 0.0f); // Đỏ chói
            } else {
                glUniform3f(glGetUniformLocation(uiShaderProgram, "textColor"), 0.8f, 0.0f, 0.0f); // Đỏ tối
            }
        }
        glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);

    }

    private void render() {
        glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);
        glUseProgram(shaderProgram);

        Matrix4f view = new Matrix4f().lookAt(cameraPos, cameraTarget, new Vector3f(0,1,0));
        Matrix4f proj = new Matrix4f().perspective((float)Math.toRadians(45), (float)width/height, 0.1f, 100f);

        glUniform3f(glGetUniformLocation(shaderProgram, "lightDir"), -0.5f, -1.0f, -0.5f);
        glUniform3f(glGetUniformLocation(shaderProgram, "lightColor"), 1.0f, 1.0f, 1.0f);

        // Ground
        Matrix4f model = new Matrix4f().translate(0, 0, 0);
        setMatrix(model, view, proj, "model");
        glUniform3f(glGetUniformLocation(shaderProgram, "objectColor"), 0.3f, 0.7f, 0.3f);
        glBindVertexArray(groundVAO);
        glDrawElements(GL_TRIANGLES, 6, GL_UNSIGNED_INT, 0);

        // Cube
        // Sphere (người chơi)
        model = new Matrix4f()
                .translate(spherePos)
                .rotateX(sphereRot.x)
                .rotateZ(sphereRot.z);
        setMatrix(model, view, proj, "model");
        glUniform3f(glGetUniformLocation(shaderProgram, "objectColor"), 0.2f, 0.6f, 1.0f); // Xanh dương
        glBindVertexArray(sphereVAO);
        glDrawElements(GL_TRIANGLES, sphereIndexCount, GL_UNSIGNED_INT, 0);

        glBindVertexArray(0);

        // Vẽ đạn
        for (Bullet b : bullets) {
            model = new Matrix4f()
                    .translate(b.pos)
                    .scale(0.2f); // đạn nhỏ
            setMatrix(model, view, proj, "model");
            glUniform3f(glGetUniformLocation(shaderProgram, "objectColor"), 1.0f, 1.0f, 0.0f); // vàng
            glBindVertexArray(cubeVAO); // dùng cube làm đạn
            glDrawElements(GL_TRIANGLES, 36, GL_UNSIGNED_INT, 0);
        }


        // Vẽ enemies (cube đỏ)
        for (Enemy e : enemies) {
            model = new Matrix4f()
                    .translate(e.pos)
                    .scale(e.size);
            setMatrix(model, view, proj, "model");
            glUniform3f(glGetUniformLocation(shaderProgram, "objectColor"), 1.0f, 0.2f, 0.2f); // Đỏ
            glBindVertexArray(cubeVAO);
            glDrawElements(GL_TRIANGLES, 36, GL_UNSIGNED_INT, 0);
        }

// UI (text overlay - dùng shader riêng hoặc simple 2D)
        glDisable(GL_DEPTH_TEST);
        glUseProgram(uiShaderProgram); // Disable shader
// Render text bằng OpenGL (hoặc dùng font library)
        glEnable(GL_DEPTH_TEST);
        // === UI: ENEMIES KILLED (NO PNG) ===
        //renderText(" " + enemiesKilled, 0.65f, 0.92f, 28.0f);
        // === UI: FPS + SCORE (GÓC TRÁI) ===
        renderText(fpsString, 0.02f, 0.92f, 28.0f); // x=0.02, y=0.92, scale=28

        // Thanh máu (UI 2D)
        glDisable(GL_DEPTH_TEST);
        glUseProgram(uiShaderProgram);
        glUniform3f(glGetUniformLocation(uiShaderProgram, "textColor"), 1.0f, 0.2f, 0.2f);

// Thanh nền
        float[] bg = {
                -0.8f, 0.95f,
                -0.8f, 0.90f,
                0.8f, 0.95f,
                0.8f, 0.90f
        };
        renderQuad(bg,false);

// Thanh máu
        float hpRatio = playerHP / MAX_HP;
        float[] hp = {
                -0.8f, 0.95f,
                -0.8f, 0.90f,
                -0.8f + 1.6f * hpRatio, 0.95f,
                -0.8f + 1.6f * hpRatio, 0.90f
        };
        glUniform3f(glGetUniformLocation(uiShaderProgram, "textColor"), 0.2f, 1.0f, 0.2f);
        renderQuad(hp,true);

        glEnable(GL_DEPTH_TEST);
        glUseProgram(shaderProgram);



    }

    private void setMatrix(Matrix4f model, Matrix4f view, Matrix4f proj, String name) {
        int loc = glGetUniformLocation(shaderProgram, name);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            FloatBuffer fb = stack.mallocFloat(16);
            glUniformMatrix4fv(glGetUniformLocation(shaderProgram, name), false, model.get(fb));
            glUniformMatrix4fv(glGetUniformLocation(shaderProgram, "view"), false, view.get(fb));
            glUniformMatrix4fv(glGetUniformLocation(shaderProgram, "projection"), false, proj.get(fb));
        }
    }

    private void setupCube() {
        cubeVAO = glGenVertexArrays();
        cubeVBO = glGenBuffers();
        cubeEBO = glGenBuffers();

        glBindVertexArray(cubeVAO);

        FloatBuffer verticesBuffer = BufferUtils.createFloatBuffer(cubeVertices.length);
        verticesBuffer.put(cubeVertices).flip();
        glBindBuffer(GL_ARRAY_BUFFER, cubeVBO);
        glBufferData(GL_ARRAY_BUFFER, verticesBuffer, GL_STATIC_DRAW);

        IntBuffer indicesBuffer = BufferUtils.createIntBuffer(cubeIndices.length);
        indicesBuffer.put(cubeIndices).flip();
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, cubeEBO);
        glBufferData(GL_ELEMENT_ARRAY_BUFFER, indicesBuffer, GL_STATIC_DRAW);

        glVertexAttribPointer(0, 3, GL_FLOAT, false, 6 * Float.BYTES, 0);
        glEnableVertexAttribArray(0);
        glVertexAttribPointer(1, 3, GL_FLOAT, false, 6 * Float.BYTES, 3 * Float.BYTES);
        glEnableVertexAttribArray(1);

        glBindVertexArray(0);
    }

    private void setupGround() {
        groundVAO = glGenVertexArrays();
        groundVBO = glGenBuffers();
        groundEBO = glGenBuffers();

        glBindVertexArray(groundVAO);

        FloatBuffer vBuf = BufferUtils.createFloatBuffer(groundVertices.length);
        vBuf.put(groundVertices).flip();
        glBindBuffer(GL_ARRAY_BUFFER, groundVBO);
        glBufferData(GL_ARRAY_BUFFER, vBuf, GL_STATIC_DRAW);

        IntBuffer iBuf = BufferUtils.createIntBuffer(groundIndices.length);
        iBuf.put(groundIndices).flip();
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, groundEBO);
        glBufferData(GL_ELEMENT_ARRAY_BUFFER, iBuf, GL_STATIC_DRAW);

        glVertexAttribPointer(0, 3, GL_FLOAT, false, 6 * Float.BYTES, 0);
        glEnableVertexAttribArray(0);
        glVertexAttribPointer(1, 3, GL_FLOAT, false, 6 * Float.BYTES, 3 * Float.BYTES);
        glEnableVertexAttribArray(1);

        glBindVertexArray(0);
    }


    private void shoot() {
        float now = (float) glfwGetTime();
        if (now - lastShootTime < SHOOT_COOLDOWN) return;
        lastShootTime = now;

        // Tìm kẻ thù gần nhất (AIM BOT)
        Enemy target = null;
        float closestDist = Float.MAX_VALUE;
        for (Enemy e : enemies) {
            float dist = cubePos.distance(e.pos);
            if (dist < closestDist) {
                closestDist = dist;
                target = e;
            }
        }

        Vector3f dir;
        if (target != null && closestDist < 20) {
            // Aim vào tâm kẻ thù
            dir = new Vector3f(target.pos.x - cubePos.x, 0, target.pos.z - cubePos.z).normalize();
        } else {
            // Aim theo camera
            dir = new Vector3f(
                    (float) java.lang.Math.cos(java.lang.Math.toRadians(cameraYaw)),
                    (float) java.lang.Math.sin(java.lang.Math.toRadians(cameraPitch)),
                    (float) java.lang.Math.sin(java.lang.Math.toRadians(cameraYaw))
            ).normalize();
        }

        Vector3f start = new Vector3f(cubePos).add(0, 0.5f, 0);
        bullets.add(new Bullet(start, dir));
    }

    private int createShaderProgram() {
        String vertexSrc = loadShader("shaders/vertex.glsl");
        String fragmentSrc = loadShader("shaders/fragment.glsl");

        int vertex = compileShader(GL_VERTEX_SHADER, vertexSrc);
        int fragment = compileShader(GL_FRAGMENT_SHADER, fragmentSrc);

        int program = glCreateProgram();
        glAttachShader(program, vertex);
        glAttachShader(program, fragment);
        glLinkProgram(program);

        if (glGetProgrami(program, GL_LINK_STATUS) == 0) {
            throw new RuntimeException("Shader link failed: " + glGetProgramInfoLog(program));
        }

        glDeleteShader(vertex);
        glDeleteShader(fragment);
        return program;
    }

    private String loadShader(String path) {
        try {
            return new String(getClass().getClassLoader().getResourceAsStream(path).readAllBytes());
        } catch (Exception e) {
            throw new RuntimeException("Failed to load shader: " + path, e);
        }
    }

    private int compileShader(int type, String src) {
        int shader = glCreateShader(type);
        glShaderSource(shader, src);
        glCompileShader(shader);
        if (glGetShaderi(shader, GL_COMPILE_STATUS) == 0) {
            throw new RuntimeException("Shader compile failed: " + glGetShaderInfoLog(shader));
        }
        return shader;
    }

    private void cleanup() {
        glDeleteVertexArrays(cubeVAO);
        glDeleteBuffers(cubeVBO);
        glDeleteBuffers(cubeEBO);
        glDeleteVertexArrays(groundVAO);
        glDeleteBuffers(groundVBO);
        glDeleteBuffers(groundEBO);
        glDeleteProgram(shaderProgram);

        glfwFreeCallbacks(window);
        glfwDestroyWindow(window);
        glfwTerminate();
    }

    public static void main(String[] args) {
        new CubeGame().run();
    }
}
