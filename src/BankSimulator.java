import java.util.*;
import java.io.*;
import java.text.DecimalFormat;

/**
 * Simulateur de succursale bancaire avec événements discrets
 * 
 * Ce simulateur modélise une banque avec deux types de clients (A et B) 
 * et deux types d'employés (caissiers et conseillers).
 * 
 * @author Votre Nom - Master 1 SIR
 * @version 1.0
 * @since 2025
 */
public class BankSimulator {
    
    // ============== CONSTANTES DE TEMPS ==============
    
    /** Nombre de secondes dans une minute */
    public static final int MINUTE = 60;
    
    /** Nombre de secondes dans une heure */
    public static final int HOUR = 3600;
    
    /** Heure d'ouverture de la banque (en secondes depuis minuit) */
    public static final double OPENING_TIME = 10 * HOUR;
    
    /** Heure de fermeture de la banque (en secondes depuis minuit) */
    public static final double CLOSING_TIME = 16 * HOUR;
    
    // ============== PARAMÈTRES DE SIMULATION ==============
    
    private int[] n; // Nombre de caissiers par période
    private int[] m; // Nombre de conseillers par période  
    private double[] lambda; // Taux d'arrivée clients A
    private double muA, sigmaA; // Service clients A
    private double muR, sigmaR; // Retards rendez-vous
    private double muB, sigmaB; // Service clients B
    private double r; // Probabilité rendez-vous
    private double p; // Probabilité no-show
    private double s; // Seuil conseillers
    private int nDays; // Nombre de jours
    
    // ============== VARIABLES DE SIMULATION ==============
    
    private double currentTime;
    private int currentDay;
    private PriorityQueue<Event> eventQueue;
    private List<CashierC> activeCashiers;
    private List<AdvisorD> activeAdvisors;
    private Queue<CustomerA> waitingQueueA;
    private Random random;
    private int customerACounter;
    private int customerBCounter;
    
    // ============== STATISTIQUES ==============
    
    private List<Double> allWaitsA;
    private List<Double> allWaitsB;
    private List<DayStatistics> dailyStats;
    
    // ============== CLASSES INTERNES ==============
    
    enum EventType {
        A_ARRIVAL, B_ARRIVAL, SERVICE_END, PERIOD_CHANGE, BANK_CLOSE
    }
    
    static class Event implements Comparable<Event> {
        double time;
        EventType type;
        Object payload;
        
        public Event(double time, EventType type, Object payload) {
            this.time = time;
            this.type = type;
            this.payload = payload;
        }
        
        @Override
        public int compareTo(Event other) {
            return Double.compare(this.time, other.time);
        }
    }
    
    static class CustomerA {
        int id;
        double arrivalTime, serviceStartTime, serviceDuration, waitingTime;
        
        public CustomerA(int id, double arrivalTime) {
            this.id = id;
            this.arrivalTime = arrivalTime;
        }
    }
    
    static class CustomerB {
        int id;
        int advisorId;
        double slotTime, arrivalTime, serviceStartTime, serviceDuration, waitingTime;
        boolean noShow;
        
        public CustomerB(int id, int advisorId, double slotTime) {
            this.id = id;
            this.advisorId = advisorId;
            this.slotTime = slotTime;
        }
    }
    
    abstract static class Server {
        int id;
        boolean busy;
        double busyUntil;
        CustomerA currentCustomerA;
        CustomerB currentCustomerB;
        
        public Server(int id) {
            this.id = id;
            this.busy = false;
            this.busyUntil = 0;
        }
        
        public boolean isAvailable(double time) {
            return !busy || time >= busyUntil;
        }
    }
    
    static class CashierC extends Server {
        public CashierC(int id) {
            super(id);
        }
    }
    
    static class AdvisorD extends Server {
        List<AppointmentSlot> calendar;
        Queue<CustomerB> waitingQueueB;
        
        public AdvisorD(int id) {
            super(id);
            this.calendar = new ArrayList<>();
            this.waitingQueueB = new LinkedList<>();
            
            for (int i = 0; i < 12; i++) {
                double slotTime = OPENING_TIME + i * 30 * MINUTE;
                calendar.add(new AppointmentSlot(slotTime));
            }
        }
        
        public double getNextAppointmentTime(double currentTime) {
            return calendar.stream()
                    .filter(slot -> slot.hasAppointment && slot.customer != null && 
                           !slot.customer.noShow && slot.slotTime > currentTime)
                    .mapToDouble(slot -> slot.slotTime)
                    .min()
                    .orElse(Double.MAX_VALUE);
        }
    }
    
    static class AppointmentSlot {
        double slotTime;
        boolean hasAppointment;
        CustomerB customer;
        
        public AppointmentSlot(double slotTime) {
            this.slotTime = slotTime;
        }
    }
    
    static class DayStatistics {
        int day;
        double totalWaitA, totalWaitB;
        int countA, countB;
        double avgWaitA, avgWaitB;
        
        public DayStatistics(int day) {
            this.day = day;
        }
        
        public void computeAverages() {
            avgWaitA = countA > 0 ? totalWaitA / countA : 0;
            avgWaitB = countB > 0 ? totalWaitB / countB : 0;
        }
    }
    
    // ============== CONSTRUCTEUR ==============
    
    public BankSimulator() {
        this.random = new Random();
        this.allWaitsA = new ArrayList<>();
        this.allWaitsB = new ArrayList<>();
        this.dailyStats = new ArrayList<>();
        this.waitingQueueA = new LinkedList<>();
        this.activeCashiers = new ArrayList<>();
        this.activeAdvisors = new ArrayList<>();
    }
    
    // ============== MÉTHODES PRINCIPALES ==============
    
    /**
     * Charge les paramètres depuis un fichier
     */
    public void loadParameters(String filename) throws IOException {
        Properties props = new Properties();
        try (FileInputStream fis = new FileInputStream(filename)) {
            props.load(fis);
        }
        
        n = new int[]{
            Integer.parseInt(props.getProperty("n1")),
            Integer.parseInt(props.getProperty("n2")),
            Integer.parseInt(props.getProperty("n3"))
        };
        
        m = new int[]{
            Integer.parseInt(props.getProperty("m1")),
            Integer.parseInt(props.getProperty("m2")),
            Integer.parseInt(props.getProperty("m3"))
        };
        
        lambda = new double[]{
            Double.parseDouble(props.getProperty("lambda1")) / HOUR,
            Double.parseDouble(props.getProperty("lambda2")) / HOUR,
            Double.parseDouble(props.getProperty("lambda3")) / HOUR
        };
        
        muA = Double.parseDouble(props.getProperty("muA_seconds"));
        sigmaA = Double.parseDouble(props.getProperty("sigmaA_seconds"));
        muR = Double.parseDouble(props.getProperty("muR_seconds"));
        sigmaR = Double.parseDouble(props.getProperty("sigmaR_seconds"));
        muB = Double.parseDouble(props.getProperty("muB_minutes")) * MINUTE;
        sigmaB = Double.parseDouble(props.getProperty("sigmaB_minutes")) * MINUTE;
        r = Double.parseDouble(props.getProperty("r"));
        p = Double.parseDouble(props.getProperty("p"));
        s = Double.parseDouble(props.getProperty("s_minutes")) * MINUTE;
        nDays = Integer.parseInt(props.getProperty("nDays"));
        
        if (props.containsKey("seed")) {
            random.setSeed(Long.parseLong(props.getProperty("seed")));
        }
    }
    
    /**
     * Lance la simulation complète
     */
    public void runSimulation() {
        System.out.println("Démarrage simulation " + nDays + " jours...");
        
        for (currentDay = 1; currentDay <= nDays; currentDay++) {
            if (currentDay % 100 == 0) {
                System.out.printf("Jour %d/%d%n", currentDay, nDays);
            }
            simulateOneDay();
        }
        
        generateResults();
        System.out.println("Simulation terminée !");
    }
    
    /**
     * Simule une journée
     */
    private void simulateOneDay() {
        initializeDay();
        DayStatistics dayStats = new DayStatistics(currentDay);
        
        while (!eventQueue.isEmpty()) {
            Event event = eventQueue.poll();
            currentTime = event.time;
            processEvent(event, dayStats);
        }
        
        dayStats.computeAverages();
        dailyStats.add(dayStats);
    }
    
    /**
     * Initialise une journée
     */
    private void initializeDay() {
        currentTime = OPENING_TIME;
        eventQueue = new PriorityQueue<>();
        activeCashiers.clear();
        activeAdvisors.clear();
        waitingQueueA.clear();
        customerACounter = 0;
        customerBCounter = 0;
        
        createEmployees(0);
        schedulePeriodicEvents();
        generateAllAppointments();
        scheduleNextArrivalA();
    }
    
    /**
     * Crée les employés pour une période
     */
    private void createEmployees(int period) {
        while (activeCashiers.size() < n[period]) {
            activeCashiers.add(new CashierC(activeCashiers.size()));
        }
        while (activeAdvisors.size() < m[period]) {
            activeAdvisors.add(new AdvisorD(activeAdvisors.size()));
        }
    }
    
    /**
     * Programme les événements périodiques
     */
    private void schedulePeriodicEvents() {
        eventQueue.add(new Event(12 * HOUR, EventType.PERIOD_CHANGE, 1));
        eventQueue.add(new Event(14 * HOUR, EventType.PERIOD_CHANGE, 2));
        eventQueue.add(new Event(CLOSING_TIME, EventType.BANK_CLOSE, null));
    }
    
    /**
     * Génère tous les rendez-vous
     */
    private void generateAllAppointments() {
        for (AdvisorD advisor : activeAdvisors) {
            generateAppointmentsForAdvisor(advisor);
        }
    }
    
    /**
     * Génère les RDV pour un conseiller
     */
    private void generateAppointmentsForAdvisor(AdvisorD advisor) {
        for (AppointmentSlot slot : advisor.calendar) {
            if (random.nextDouble() < r) {
                slot.hasAppointment = true;
                CustomerB customer = new CustomerB(customerBCounter++, advisor.id, slot.slotTime);
                slot.customer = customer;
                
                if (random.nextDouble() < p) {
                    customer.noShow = true;
                } else {
                    double delay = generateNormal(muR, sigmaR);
                    customer.arrivalTime = Math.max(OPENING_TIME, slot.slotTime + delay);
                    
                    if (customer.arrivalTime <= CLOSING_TIME + 4 * HOUR) {
                        eventQueue.add(new Event(customer.arrivalTime, EventType.B_ARRIVAL, customer));
                    }
                }
            }
        }
    }
    
    /**
     * Programme la prochaine arrivée A
     */
    private void scheduleNextArrivalA() {
        int period = getCurrentPeriod();
        if (period < 3 && currentTime < CLOSING_TIME) {
            double delay = generateExponential(lambda[period]);
            double nextArrival = currentTime + delay;
            
            if (nextArrival < CLOSING_TIME) {
                eventQueue.add(new Event(nextArrival, EventType.A_ARRIVAL, null));
            }
        }
    }
    
    /**
     * Détermine la période actuelle
     */
    private int getCurrentPeriod() {
        if (currentTime < 12 * HOUR) return 0;
        else if (currentTime < 14 * HOUR) return 1;
        else return 2;
    }
    
    /**
     * Traite un événement
     */
    private void processEvent(Event event, DayStatistics dayStats) {
        switch (event.type) {
            case A_ARRIVAL:
                handleArrivalA();
                break;
            case B_ARRIVAL:
                handleArrivalB(event);
                break;
            case SERVICE_END:
                handleServiceEnd(event, dayStats);
                break;
            case PERIOD_CHANGE:
                handlePeriodChange(event);
                break;
            case BANK_CLOSE:
                break; // Plus de nouvelles arrivées
        }
    }
    
    /**
     * Gère l'arrivée d'un client A
     */
    private void handleArrivalA() {
        CustomerA customer = new CustomerA(customerACounter++, currentTime);
        Server server = findServerForCustomerA();
        
        if (server != null) {
            startServiceA(customer, server);
        } else {
            waitingQueueA.add(customer);
        }
        
        scheduleNextArrivalA();
    }
    
    /**
     * Trouve un serveur pour client A
     */
    private Server findServerForCustomerA() {
        for (CashierC cashier : activeCashiers) {
            if (cashier.isAvailable(currentTime)) {
                return cashier;
            }
        }
        
        for (AdvisorD advisor : activeAdvisors) {
            if (advisor.isAvailable(currentTime)) {
                double nextAppointment = advisor.getNextAppointmentTime(currentTime);
                if (nextAppointment - currentTime > s) {
                    return advisor;
                }
            }
        }
        return null;
    }
    
    /**
     * Démarre service client A
     */
    private void startServiceA(CustomerA customer, Server server) {
        customer.serviceStartTime = currentTime;
        customer.waitingTime = currentTime - customer.arrivalTime;
        customer.serviceDuration = generateLogNormal(muA, sigmaA);
        
        server.busy = true;
        server.busyUntil = currentTime + customer.serviceDuration;
        server.currentCustomerA = customer;
        
        eventQueue.add(new Event(server.busyUntil, EventType.SERVICE_END, server));
    }
    
    /**
     * Gère l'arrivée d'un client B
     */
    private void handleArrivalB(Event event) {
        CustomerB customer = (CustomerB) event.payload;
        AdvisorD advisor = activeAdvisors.get(customer.advisorId);
        
        advisor.waitingQueueB.add(customer);
        
        if (advisor.isAvailable(currentTime) && advisor.waitingQueueB.peek() == customer) {
            startServiceB(customer, advisor);
        }
    }
    
    /**
     * Démarre service client B
     */
    private void startServiceB(CustomerB customer, AdvisorD advisor) {
        customer.serviceStartTime = currentTime;
        customer.waitingTime = currentTime - customer.arrivalTime;
        customer.serviceDuration = generateLogNormal(muB, sigmaB);
        
        advisor.busy = true;
        advisor.busyUntil = currentTime + customer.serviceDuration;
        advisor.currentCustomerB = customer;
        advisor.waitingQueueB.poll();
        
        eventQueue.add(new Event(advisor.busyUntil, EventType.SERVICE_END, advisor));
    }
    
    /**
     * Gère la fin de service
     */
    private void handleServiceEnd(Event event, DayStatistics dayStats) {
        Server server = (Server) event.payload;
        server.busy = false;
        
        if (server.currentCustomerA != null) {
            CustomerA customer = server.currentCustomerA;
            allWaitsA.add(customer.waitingTime);
            dayStats.totalWaitA += customer.waitingTime;
            dayStats.countA++;
            server.currentCustomerA = null;
        }
        
        if (server.currentCustomerB != null) {
            CustomerB customer = server.currentCustomerB;
            allWaitsB.add(customer.waitingTime);
            dayStats.totalWaitB += customer.waitingTime;
            dayStats.countB++;
            server.currentCustomerB = null;
        }
        
        assignNextCustomer(server);
    }
    
    /**
     * Affecte le prochain client
     */
    private void assignNextCustomer(Server server) {
        if (server instanceof AdvisorD) {
            AdvisorD advisor = (AdvisorD) server;
            
            if (!advisor.waitingQueueB.isEmpty()) {
                CustomerB nextB = advisor.waitingQueueB.peek();
                startServiceB(nextB, advisor);
                return;
            }
            
            if (!waitingQueueA.isEmpty()) {
                double nextAppointment = advisor.getNextAppointmentTime(currentTime);
                if (nextAppointment - currentTime > s) {
                    CustomerA nextA = waitingQueueA.poll();
                    startServiceA(nextA, advisor);
                }
            }
        } else if (server instanceof CashierC && !waitingQueueA.isEmpty()) {
            CustomerA nextA = waitingQueueA.poll();
            startServiceA(nextA, (CashierC) server);
        }
    }
    
    /**
     * Gère changement de période
     */
    private void handlePeriodChange(Event event) {
        int period = (Integer) event.payload;
        createEmployees(period);
    }
    
    // ============== GÉNÉRATEURS ALÉATOIRES ==============
    
    private double generateLogNormal(double mean, double stdDev) {
        double variance = stdDev * stdDev;
        double sigmaLn = Math.sqrt(Math.log(1 + variance / (mean * mean)));
        double muLn = Math.log(mean * mean / Math.sqrt(variance + mean * mean));
        return Math.exp(muLn + sigmaLn * random.nextGaussian());
    }
    
    private double generateNormal(double mean, double stdDev) {
        return mean + stdDev * random.nextGaussian();
    }
    
    private double generateExponential(double rate) {
        return -Math.log(1 - random.nextDouble()) / rate;
    }
    
    // ============== GÉNÉRATION DES RÉSULTATS ==============
    
    /**
     * Génère tous les fichiers de résultats
     */
    private void generateResults() {
        try {
            writeWaitingTimes("waits_A.csv", allWaitsA);
            writeWaitingTimes("waits_B.csv", allWaitsB);
            writeSummary("results_summary.csv");
            displayResults();
        } catch (IOException e) {
            System.err.println("Erreur écriture fichiers: " + e.getMessage());
        }
    }
    
    /**
     * Écrit les temps d'attente individuels
     */
    private void writeWaitingTimes(String filename, List<Double> waits) throws IOException {
        try (PrintWriter writer = new PrintWriter(new FileWriter(filename))) {
            writer.println("waiting_time_seconds");
            for (double wait : waits) {
                writer.printf("%.2f%n", wait);
            }
        }
    }
    
    /**
     * Écrit le fichier de synthèse
     */
    private void writeSummary(String filename) throws IOException {
        try (PrintWriter writer = new PrintWriter(new FileWriter(filename))) {
            writer.println("day,total_wait_A,count_A,avg_wait_A,total_wait_B,count_B,avg_wait_B");
            
            for (DayStatistics stats : dailyStats) {
                writer.printf("%d,%.2f,%d,%.2f,%.2f,%d,%.2f%n",
                    stats.day, stats.totalWaitA, stats.countA, stats.avgWaitA,
                    stats.totalWaitB, stats.countB, stats.avgWaitB);
            }
        }
    }
    
    /**
     * Affiche les résultats principaux
     */
    private void displayResults() {
        DecimalFormat df = new DecimalFormat("#.##");
        
        System.out.println("\n" + "=".repeat(60));
        System.out.println("RÉSULTATS DE SIMULATION");
        System.out.println("=".repeat(60));
        
        if (!allWaitsA.isEmpty()) {
            double avgA = allWaitsA.stream().mapToDouble(Double::doubleValue).average().orElse(0);
            System.out.printf("CLIENTS A: %d clients, attente moyenne = %s min%n", 
                allWaitsA.size(), df.format(avgA/60));
        }
        
        if (!allWaitsB.isEmpty()) {
            double avgB = allWaitsB.stream().mapToDouble(Double::doubleValue).average().orElse(0);
            System.out.printf("CLIENTS B: %d clients, attente moyenne = %s min%n", 
                allWaitsB.size(), df.format(avgB/60));
        }
        
        System.out.println("=".repeat(60));
        System.out.println("Fichiers générés: waits_A.csv, waits_B.csv, results_summary.csv");
    }
    
    // ============== MÉTHODE PRINCIPALE ==============
    
    public static void main(String[] args) {
        if (args.length != 1) {
            System.out.println("Usage: java BankSimulator parameters.properties");
            return;
        }
        
        BankSimulator simulator = new BankSimulator();
        
        try {
            simulator.loadParameters(args[0]);
            simulator.runSimulation();
        } catch (IOException e) {
            System.err.println("Erreur: " + e.getMessage());
        }
    }
}