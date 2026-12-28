using UnityEngine;

[RequireComponent(typeof(CharacterController))]
public class TrainingPlayerController : MonoBehaviour
{
    [SerializeField] private float walkSpeed = 4.2f;
    [SerializeField] private float sprintSpeed = 6.2f;
    [SerializeField] private float turnSpeed = 720f;
    [SerializeField] private float kickRange = 2.1f;

    private CharacterController controller;
    private TrainingBall ball;
    private Vector2 moveInput;
    private bool sprinting;

    public void Initialize(TrainingBall trainingBall)
    {
        ball = trainingBall;
    }

    private void Awake()
    {
        controller = GetComponent<CharacterController>();
    }

    private void Update()
    {
        if (controller == null) controller = GetComponent<CharacterController>();

        Vector3 move = new Vector3(moveInput.x, 0f, moveInput.y);
#if UNITY_EDITOR || UNITY_STANDALONE
        if (moveInput.sqrMagnitude < 0.01f)
            move = new Vector3(Input.GetAxisRaw("Horizontal"), 0f, Input.GetAxisRaw("Vertical"));
        sprinting = sprinting || Input.GetKey(KeyCode.LeftShift);
        if (Input.GetKeyDown(KeyCode.Space)) Shoot();
#endif
        if (move.sqrMagnitude > 1f) move.Normalize();

        if (move.sqrMagnitude > 0.001f)
        {
            Quaternion target = Quaternion.LookRotation(move, Vector3.up);
            transform.rotation = Quaternion.RotateTowards(transform.rotation, target, turnSpeed * Time.deltaTime);
        }

        float speed = sprinting ? sprintSpeed : walkSpeed;
        controller.SimpleMove(move * speed);
        sprinting = false;
    }

    public void SetMoveInput(Vector2 input) => moveInput = Vector2.ClampMagnitude(input, 1f);
    public void SetSprinting(bool value) => sprinting = value;

    public void Pass()
    {
        Kick(7.5f);
    }

    public void Shoot()
    {
        Kick(11.5f);
    }

    private void Kick(float power)
    {
        if (ball == null || Vector3.Distance(transform.position, ball.transform.position) > kickRange) return;
        Vector3 direction = transform.forward;
        ball.Kick(direction, power);
    }
}
